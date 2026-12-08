package com.downly.app.data.local

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_tasks WHERE status IN ('QUEUED','DOWNLOADING','PROCESSING','PAUSED') ORDER BY createdAt ASC")
    fun observeQueue(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE status IN ('COMPLETED','FAILED','CANCELED') ORDER BY updatedAt DESC")
    fun observeHistory(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun getQueuedTasks(): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE id = :id")
    suspend fun getById(id: String): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: DownloadTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<DownloadTaskEntity>)

    @Query("UPDATE download_tasks SET status = :status, progress = :progress, speedText = :speed, etaText = :eta, sizeText = CASE WHEN :size != '' THEN :size ELSE sizeText END, updatedAt = :now WHERE id = :id")
    suspend fun updateProgress(
        id: String, status: TaskStatus, progress: Float,
        speed: String, eta: String, size: String, now: Long = System.currentTimeMillis()
    )

    @Query("UPDATE download_tasks SET status = :status, errorMessage = :err, errorHint = :hint, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: String, status: TaskStatus, err: String = "", hint: String = "none", now: Long = System.currentTimeMillis())

    @Query("UPDATE download_tasks SET status = 'COMPLETED', progress = 100.0, outputFilePath = :path, updatedAt = :now WHERE id = :id")
    suspend fun markCompleted(id: String, path: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE download_tasks SET status = 'PAUSED' WHERE status IN ('DOWNLOADING', 'PROCESSING')")
    suspend fun pauseInterruptedTasks()

    @Query("UPDATE download_tasks SET status = 'QUEUED' WHERE status = 'PAUSED'")
    suspend fun resumeAllPaused()

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM download_tasks WHERE status IN ('COMPLETED','FAILED','CANCELED')")
    suspend fun clearHistory()
}

@Database(entities = [DownloadTaskEntity::class], version = 1, exportSchema = false)
abstract class DownlyDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile private var INSTANCE: DownlyDatabase? = null
        fun getInstance(context: Context): DownlyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext, DownlyDatabase::class.java, "downly.db"
                ).build().also { INSTANCE = it }
            }
    }
}
