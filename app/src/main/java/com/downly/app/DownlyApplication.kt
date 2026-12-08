package com.downly.app

import android.app.Application
import android.util.Log
import com.downly.app.data.local.DownlyDatabase
import com.downly.app.data.prefs.SettingsStore
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DownlyApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database by lazy { DownlyDatabase.getInstance(this) }
    val settingsStore by lazy { SettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            try {
                YoutubeDL.getInstance().init(this@DownlyApplication)
                FFmpeg.getInstance().init(this@DownlyApplication)
                Aria2c.getInstance().init(this@DownlyApplication)
            } catch (e: Exception) {
                Log.e("DownlyInit", "فشل تهيئة المحرك", e)
            }
            database.downloadDao().pauseInterruptedTasks()
        }
    }
}
