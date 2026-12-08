package com.downly.app.engine

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.downly.app.DownlyApplication
import com.downly.app.MainActivity
import com.downly.app.data.local.DownloadTaskEntity
import com.downly.app.data.local.TaskStatus
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedOrCanceledFlags = ConcurrentHashMap<String, TaskStatus>()

    private val app by lazy { application as DownlyApplication }
    private val dao by lazy { app.database.downloadDao() }
    private val settingsStore by lazy { app.settingsStore }

    companion object {
        private const val CHANNEL_ID = "downly_downloads"
        private const val NOTIF_ID = 1001
        const val ACTION_START_QUEUE = "ACTION_START_QUEUE"
        const val ACTION_PAUSE_TASK = "ACTION_PAUSE_TASK"
        const val ACTION_CANCEL_TASK = "ACTION_CANCEL_TASK"
        const val ACTION_PAUSE_ALL = "ACTION_PAUSE_ALL"
        const val EXTRA_TASK_ID = "EXTRA_TASK_ID"

        fun enqueueStart(context: Context) {
            val i = Intent(context, DownloadForegroundService::class.java).apply { action = ACTION_START_QUEUE }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i)
            else context.startService(i)
        }

        fun sendAction(context: Context, action: String, taskId: String? = null) {
            val i = Intent(context, DownloadForegroundService::class.java).apply {
                this.action = action
                taskId?.let { putExtra(EXTRA_TASK_ID, it) }
            }
            context.startService(i)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification("جارٍ تجهيز قائمة التحميل...", 0, true))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_QUEUE -> scope.launch { dispatchNext() }
            ACTION_PAUSE_TASK -> intent.getStringExtra(EXTRA_TASK_ID)?.let { pauseTask(it) }
            ACTION_CANCEL_TASK -> intent.getStringExtra(EXTRA_TASK_ID)?.let { cancelTask(it) }
            ACTION_PAUSE_ALL -> pauseAll()
        }
        return START_NOT_STICKY
    }

    private suspend fun dispatchNext() {
        val settings = settingsStore.settingsFlow.first()
        val queued = dao.getQueuedTasks()
        for (task in queued) {
            if (activeJobs.size >= settings.maxConcurrent) break
            if (activeJobs.containsKey(task.id)) continue
            startTask(task)
        }
        if (activeJobs.isEmpty() && dao.getQueuedTasks().isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startTask(task: DownloadTaskEntity) {
        pausedOrCanceledFlags.remove(task.id)
        val job = scope.launch {
            try {
                val settings = settingsStore.settingsFlow.first()
                dao.updateProgress(task.id, TaskStatus.DOWNLOADING, task.progress, "", "", "")
                val request = DownloadEngine.buildDownloadRequest(task, settings)

                var detectedFilePath = ""
                val speedRegex = Regex("at\\s+(\\S+/s)")
                val sizeRegex = Regex("of\\s+~?(\\S+)")
                val destRegex = Regex("(?:Destination:|Merging formats into)\\s+\"?([^\"]+)\"?")

                YoutubeDL.getInstance().execute(request, task.id) { progress, etaInSeconds, line ->
                    val speed = speedRegex.find(line)?.groupValues?.get(1) ?: ""
                    val size = sizeRegex.find(line)?.groupValues?.get(1) ?: ""
                    val eta = if (etaInSeconds > 0) DownloadEngine.formatDuration(etaInSeconds) else ""
                    destRegex.find(line)?.groupValues?.get(1)?.let { detectedFilePath = it.trim() }

                    val isMerging = line.contains("[Merger]") || line.contains("[ExtractAudio]") || line.contains("[FFmpeg")
                    val status = if (isMerging) TaskStatus.PROCESSING else TaskStatus.DOWNLOADING
                    val safeProgress = if (progress >= 0f) progress else task.progress

                    scope.launch {
                        dao.updateProgress(task.id, status, safeProgress, speed, eta, size)
                        updateNotification(task.title, safeProgress.toInt(), activeJobs.size)
                    }
                }

                if (!pausedOrCanceledFlags.containsKey(task.id)) {
                    dao.markCompleted(task.id, detectedFilePath)
                }
            } catch (e: Exception) {
                val manualFlag = pausedOrCanceledFlags.remove(task.id)
                when (manualFlag) {
                    TaskStatus.PAUSED -> dao.updateStatus(task.id, TaskStatus.PAUSED)
                    TaskStatus.CANCELED -> {
                        cleanupTempFiles(task)
                        dao.updateStatus(task.id, TaskStatus.CANCELED)
                    }
                    else -> {
                        val mapped = SmartErrorMapper.map(e.message)
                        dao.updateStatus(task.id, TaskStatus.FAILED, mapped.message, mapped.hint)
                    }
                }
            } finally {
                activeJobs.remove(task.id)
                dispatchNext()
            }
        }
        activeJobs[task.id] = job
    }

    private fun pauseTask(taskId: String) {
        pausedOrCanceledFlags[taskId] = TaskStatus.PAUSED
        YoutubeDL.getInstance().destroyProcessById(taskId)
        scope.launch { dao.updateStatus(taskId, TaskStatus.PAUSED) }
    }

    private fun cancelTask(taskId: String) {
        pausedOrCanceledFlags[taskId] = TaskStatus.CANCELED
        YoutubeDL.getInstance().destroyProcessById(taskId)
        scope.launch {
            dao.getById(taskId)?.let { cleanupTempFiles(it) }
            dao.updateStatus(taskId, TaskStatus.CANCELED)
        }
    }

    private fun pauseAll() {
        scope.launch {
            activeJobs.keys.forEach { pauseTask(it) }
            dao.getQueuedTasks().forEach { dao.updateStatus(it.id, TaskStatus.PAUSED) }
        }
    }

    private fun cleanupTempFiles(task: DownloadTaskEntity) {
        val dir = File(task.outputDir)
        if (!dir.exists()) return
        dir.listFiles()?.forEach { f ->
            if (f.name.endsWith(".part") || f.name.endsWith(".ytdl")) {
                f.delete()
            }
        }
    }

    private fun updateNotification(title: String, progress: Int, activeCount: Int) {
        val subtitle = if (activeCount > 1) "$title (+${activeCount - 1} مهام أخرى)" else title
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(subtitle, progress, false))
    }

    private fun buildNotification(text: String, progress: Int, indeterminate: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downly")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .setContentIntent(openIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "التحميلات النشطة", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
