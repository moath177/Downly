package com.downly.app.engine

import com.downly.app.data.local.DownloadTaskEntity
import com.downly.app.data.prefs.DownlySettings
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File

data class QualityOption(
    val label: String,
    val formatSelector: String,
    val audioOnlyFormat: String? = null,
    val approxSize: String = ""
)

data class PlaylistEntry(
    val id: String,
    val title: String,
    val url: String,
    val durationText: String
)

data class MediaPreview(
    val url: String,
    val title: String,
    val platform: String,
    val uploader: String,
    val thumbnailUrl: String,
    val durationText: String,
    val isPlaylist: Boolean,
    val playlistEntries: List<PlaylistEntry> = emptyList(),
    val qualities: List<QualityOption> = defaultQualities()
)

fun defaultQualities() = listOf(
    QualityOption("أفضل جودة متاحة", "bestvideo+bestaudio/best"),
    QualityOption("2160p 4K", "bestvideo[height<=2160]+bestaudio/best[height<=2160]"),
    QualityOption("1440p 2K", "bestvideo[height<=1440]+bestaudio/best[height<=1440]"),
    QualityOption("1080p", "bestvideo[height<=1080]+bestaudio/best[height<=1080]"),
    QualityOption("720p", "bestvideo[height<=720]+bestaudio/best[height<=720]"),
    QualityOption("480p", "bestvideo[height<=480]+bestaudio/best[height<=480]"),
    QualityOption("360p", "bestvideo[height<=360]+bestaudio/best[height<=360]"),
    QualityOption("240p", "bestvideo[height<=240]+bestaudio/best[height<=240]"),
    QualityOption("صوت فقط — MP3 أعلى جودة", "bestaudio/best", audioOnlyFormat = "mp3"),
    QualityOption("صوت فقط — M4A جودة أصلية", "bestaudio[ext=m4a]/bestaudio/best", audioOnlyFormat = "m4a")
)

object DownloadEngine {

    fun fetchMetadata(url: String, settings: DownlySettings): MediaPreview {
        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--flat-playlist")
            addOption("--no-warnings")
            if (settings.proxyUrl.isNotBlank()) addOption("--proxy", settings.proxyUrl)
            if (settings.cookieFilePath.isNotBlank() && File(settings.cookieFilePath).exists()) {
                addOption("--cookies", settings.cookieFilePath)
            }
        }
        val response = YoutubeDL.getInstance().execute(request)
        val json = JSONObject(response.out)

        val isPlaylist = json.optString("_type") == "playlist" || json.has("entries")
        val entries = mutableListOf<PlaylistEntry>()
        if (isPlaylist) {
            val arr = json.optJSONArray("entries")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val entryUrl = item.optString("webpage_url").ifBlank {
                        item.optString("url").let {
                            if (it.startsWith("http")) it else "https://www.youtube.com/watch?v=${item.optString("id")}"
                        }
                    }
                    entries.add(
                        PlaylistEntry(
                            id = item.optString("id", "$i"),
                            title = item.optString("title", "فيديو #${i + 1}"),
                            url = entryUrl,
                            durationText = formatDuration(item.optLong("duration", 0L))
                        )
                    )
                }
            }
        }

        val heightSizes = mutableMapOf<Int, Long>()
        val formats = json.optJSONArray("formats")
        if (formats != null) {
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                val h = f.optInt("height", 0)
                val size = f.optLong("filesize", f.optLong("filesize_approx", 0L))
                if (h > 0 && size > 0) {
                    val current = heightSizes[h] ?: 0L
                    if (size > current) heightSizes[h] = size
                }
            }
        }

        val qualities = defaultQualities().map { q ->
            val h = Regex("(\\d+)p").find(q.label)?.groupValues?.get(1)?.toIntOrNull()
            val sz = h?.let { heightSizes[it] } ?: 0L
            if (sz > 0) q.copy(approxSize = formatBytes(sz)) else q
        }

        return MediaPreview(
            url = url,
            title = json.optString("title", "بدون عنوان"),
            platform = json.optString("extractor_key", json.optString("extractor", "")),
            uploader = json.optString("uploader", json.optString("channel", "")),
            thumbnailUrl = json.optString("thumbnail", ""),
            durationText = if (isPlaylist) "${entries.size} فيديو" else formatDuration(json.optLong("duration", 0L)),
            isPlaylist = isPlaylist,
            playlistEntries = entries,
            qualities = qualities
        )
    }

    fun buildDownloadRequest(task: DownloadTaskEntity, settings: DownlySettings): YoutubeDLRequest {
        val outDir = File(task.outputDir).apply { if (!exists()) mkdirs() }
        return YoutubeDLRequest(task.url).apply {
            addOption("--continue")
            addOption("--no-playlist")
            addOption("--newline")
            addOption("--no-mtime")
            addOption("-o", File(outDir, "%(title).120B [%(id)s].%(ext)s").absolutePath)

            if (task.audioOnlyFormat != null) {
                addOption("-x")
                addOption("--audio-format", task.audioOnlyFormat)
                addOption("--audio-quality", "0")
                addOption("--embed-thumbnail")
                addOption("--add-metadata")
            } else {
                addOption("-f", task.formatSelector)
                addOption("--merge-output-format", "mp4")
                addOption("--add-metadata")
            }

            if (task.downloadSubtitles) {
                addOption("--write-subs")
                addOption("--write-auto-subs")
                addOption("--sub-langs", task.subtitleLangs.ifBlank { "ar,en" })
                if (task.embedSubtitles && task.audioOnlyFormat == null) {
                    addOption("--embed-subs")
                }
            }

            if (task.trimStart.isNotBlank() && task.trimEnd.isNotBlank()) {
                addOption("--download-sections", "*${task.trimStart}-${task.trimEnd}")
                addOption("--force-keyframes-at-cuts")
            }

            if (settings.speedLimit.isNotBlank()) addOption("--limit-rate", settings.speedLimit)
            if (settings.proxyUrl.isNotBlank()) addOption("--proxy", settings.proxyUrl)

            val cookiePath = when (task.cookieOverrideMode) {
                "NONE" -> ""
                "CUSTOM" -> task.cookieOverridePath
                else -> settings.cookieFilePath
            }
            if (cookiePath.isNotBlank() && File(cookiePath).exists()) {
                addOption("--cookies", cookiePath)
            }
        }
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0) return ""
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun formatBytes(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
    }
}
