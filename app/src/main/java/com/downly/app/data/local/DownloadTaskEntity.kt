package com.downly.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class TaskStatus { QUEUED, DOWNLOADING, PROCESSING, PAUSED, COMPLETED, FAILED, CANCELED }

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val platform: String = "",
    val thumbnailUrl: String = "",
    val qualityLabel: String = "أفضل جودة متاحة",
    val formatSelector: String = "bestvideo+bestaudio/best",
    val audioOnlyFormat: String? = null,
    val outputDir: String,
    val outputFilePath: String = "",
    val status: TaskStatus = TaskStatus.QUEUED,
    val progress: Float = 0f,
    val speedText: String = "",
    val etaText: String = "",
    val sizeText: String = "",
    val downloadSubtitles: Boolean = false,
    val subtitleLangs: String = "ar,en",
    val embedSubtitles: Boolean = false,
    val trimStart: String = "",
    val trimEnd: String = "",
    val cookieOverrideMode: String = "DEFAULT",
    val cookieOverridePath: String = "",
    val errorMessage: String = "",
    val errorHint: String = "none",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
