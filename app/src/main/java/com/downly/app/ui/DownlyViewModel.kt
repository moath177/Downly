package com.downly.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.downly.app.DownlyApplication
import com.downly.app.data.local.DownloadTaskEntity
import com.downly.app.data.local.TaskStatus
import com.downly.app.data.prefs.DownlySettings
import com.downly.app.engine.*
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class DownlyViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DownlyApplication
    private val dao = app.database.downloadDao()
    val settingsStore = app.settingsStore

    val settings: StateFlow<DownlySettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DownlySettings(outputDir = settingsStore.defaultDir))

    val queue: StateFlow<List<DownloadTaskEntity>> = dao.observeQueue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<DownloadTaskEntity>> = dao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _preview = MutableStateFlow<MediaPreview?>(null)
    val preview: StateFlow<MediaPreview?> = _preview

    private val _isFetching = MutableStateFlow(false)
    val isFetching: StateFlow<Boolean> = _isFetching

    private val _fetchError = MutableStateFlow<String?>(null)
    val fetchError: StateFlow<String?> = _fetchError

    private val _engineStatus = MutableStateFlow("")
    val engineStatus: StateFlow<String> = _engineStatus

    fun fetchUrl(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("http")) return
        viewModelScope.launch(Dispatchers.IO) {
            _isFetching.value = true
            _fetchError.value = null
            try {
                _preview.value = DownloadEngine.fetchMetadata(clean, settings.value)
            } catch (e: Exception) {
                _fetchError.value = SmartErrorMapper.map(e.message).message
                _preview.value = null
            } finally {
                _isFetching.value = false
            }
        }
    }

    fun enqueueSingle(
        url: String,
        title: String,
        platform: String,
        thumbnail: String,
        quality: QualityOption,
        outputDir: String,
        subtitles: Boolean,
        subLangs: String,
        embedSubs: Boolean,
        trimStart: String,
        trimEnd: String,
        cookieMode: String,
        cookiePath: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsert(
                DownloadTaskEntity(
                    url = url.trim(),
                    title = title.ifBlank { url.trim() },
                    platform = platform,
                    thumbnailUrl = thumbnail,
                    qualityLabel = quality.label,
                    formatSelector = quality.formatSelector,
                    audioOnlyFormat = quality.audioOnlyFormat,
                    outputDir = outputDir,
                    downloadSubtitles = subtitles,
                    subtitleLangs = subLangs,
                    embedSubtitles = embedSubs,
                    trimStart = trimStart.trim(),
                    trimEnd = trimEnd.trim(),
                    cookieOverrideMode = cookieMode,
                    cookieOverridePath = cookiePath
                )
            )
            DownloadForegroundService.enqueueStart(app)
        }
    }

    fun enqueueBatch(urls: List<String>, quality: QualityOption, outputDir: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val tasks = urls.mapNotNull { raw ->
                val u = raw.trim()
                if (u.startsWith("http")) {
                    DownloadTaskEntity(
                        url = u, title = u,
                        qualityLabel = quality.label,
                        formatSelector = quality.formatSelector,
                        audioOnlyFormat = quality.audioOnlyFormat,
                        outputDir = outputDir
                    )
                } else null
            }
            if (tasks.isNotEmpty()) {
                dao.upsertAll(tasks)
                DownloadForegroundService.enqueueStart(app)
            }
        }
    }

    fun pauseTask(id: String) = DownloadForegroundService.sendAction(app, DownloadForegroundService.ACTION_PAUSE_TASK, id)
    fun cancelTask(id: String) = DownloadForegroundService.sendAction(app, DownloadForegroundService.ACTION_CANCEL_TASK, id)
    fun pauseAll() = DownloadForegroundService.sendAction(app, DownloadForegroundService.ACTION_PAUSE_ALL)

    fun resumeTask(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.updateStatus(id, TaskStatus.QUEUED)
            DownloadForegroundService.enqueueStart(app)
        }
    }

    fun resumeAll() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.resumeAllPaused()
            DownloadForegroundService.enqueueStart(app)
        }
    }

    fun deleteHistoryItem(id: String) = viewModelScope.launch(Dispatchers.IO) { dao.deleteById(id) }
    fun clearHistory() = viewModelScope.launch(Dispatchers.IO) { dao.clearHistory() }
    fun toggleDarkMode() = viewModelScope.launch { settingsStore.setDarkMode(!settings.value.darkMode) }

    fun updateYoutubeDl() {
        viewModelScope.launch(Dispatchers.IO) {
            _engineStatus.value = "جارٍ التحقق من تحديثات yt-dlp..."
            try {
                val res = YoutubeDL.getInstance().updateYoutubeDL(app)
                _engineStatus.value = when (res) {
                    YoutubeDL.UpdateStatus.DONE -> "تم تحديث yt-dlp بنجاح."
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "محرك yt-dlp على أحدث إصدار."
                    else -> "تعذّر التحديث حالياً."
                }
            } catch (e: Exception) {
                _engineStatus.value = "فشل التحديث: ${e.message}"
            }
        }
    }
}
