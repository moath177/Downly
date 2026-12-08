package com.downly.app.data.prefs

import android.content.Context
import android.os.Environment
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.dataStore by preferencesDataStore(name = "downly_settings")

data class DownlySettings(
    val darkMode: Boolean = true,
    val outputDir: String = "",
    val clipboardMonitor: Boolean = true,
    val maxConcurrent: Int = 2,
    val speedLimit: String = "",
    val proxyUrl: String = "",
    val cookieFilePath: String = "",
    val defaultSubLangs: String = "ar,en",
    val defaultEmbedSubs: Boolean = false
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val OUTPUT_DIR = stringPreferencesKey("output_dir")
        val CLIPBOARD = booleanPreferencesKey("clipboard_monitor")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val SPEED_LIMIT = stringPreferencesKey("speed_limit")
        val PROXY_URL = stringPreferencesKey("proxy_url")
        val COOKIE_PATH = stringPreferencesKey("cookie_path")
        val SUB_LANGS = stringPreferencesKey("sub_langs")
        val EMBED_SUBS = booleanPreferencesKey("embed_subs")
    }

    val defaultDir: String by lazy {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Downly"
        )
        if (!dir.exists()) dir.mkdirs()
        dir.absolutePath
    }

    val settingsFlow: Flow<DownlySettings> = context.dataStore.data.map { p ->
        DownlySettings(
            darkMode = p[Keys.DARK_MODE] ?: true,
            outputDir = p[Keys.OUTPUT_DIR]?.takeIf { it.isNotBlank() } ?: defaultDir,
            clipboardMonitor = p[Keys.CLIPBOARD] ?: true,
            maxConcurrent = (p[Keys.MAX_CONCURRENT] ?: 2).coerceIn(1, 6),
            speedLimit = p[Keys.SPEED_LIMIT] ?: "",
            proxyUrl = p[Keys.PROXY_URL] ?: "",
            cookieFilePath = p[Keys.COOKIE_PATH] ?: "",
            defaultSubLangs = p[Keys.SUB_LANGS] ?: "ar,en",
            defaultEmbedSubs = p[Keys.EMBED_SUBS] ?: false
        )
    }

    suspend fun update(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setDarkMode(v: Boolean) = update { it[Keys.DARK_MODE] = v }
    suspend fun setOutputDir(v: String) = update { it[Keys.OUTPUT_DIR] = v }
    suspend fun setClipboardMonitor(v: Boolean) = update { it[Keys.CLIPBOARD] = v }
    suspend fun setMaxConcurrent(v: Int) = update { it[Keys.MAX_CONCURRENT] = v.coerceIn(1, 6) }
    suspend fun setSpeedLimit(v: String) = update { it[Keys.SPEED_LIMIT] = v.trim() }
    suspend fun setProxyUrl(v: String) = update { it[Keys.PROXY_URL] = v.trim() }
    suspend fun setCookiePath(v: String) = update { it[Keys.COOKIE_PATH] = v }
    suspend fun setDefaultSubLangs(v: String) = update { it[Keys.SUB_LANGS] = v.trim() }
    suspend fun setDefaultEmbedSubs(v: Boolean) = update { it[Keys.EMBED_SUBS] = v }
}
