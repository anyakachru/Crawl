package com.crawl.app.data

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Manages local, permanent, app-private storage for crawl memory photos.
 * Photos are stored under:
 * context.filesDir/crawl_memories/{userId}/{crawlId}/{uniquePhotoId}.jpg
 */
class CrawlMemoriesRepository {

    suspend fun savePhoto(
        context: Context,
        userId: String,
        crawlId: String,
        tempUri: Uri
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(userId.isNotBlank()) { "User ID cannot be blank" }
            require(crawlId.isNotBlank()) { "Crawl ID cannot be blank" }

            val memoryDir = getCrawlMemoryDir(context, userId, crawlId)
            if (!memoryDir.exists()) {
                check(memoryDir.mkdirs()) { "Failed to create directory: ${memoryDir.absolutePath}" }
            }

            val uniquePhotoId = UUID.randomUUID().toString()
            val destFile = File(memoryDir, "$uniquePhotoId.jpg")

            context.contentResolver.openInputStream(tempUri)?.use { inputStream ->
                destFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: error("Could not open input stream for URI: $tempUri")

            check(destFile.exists() && destFile.length() > 0) { "Destination file is empty or missing" }
            Log.d(TAG, "Saved crawl memory photo to ${destFile.absolutePath}")
            destFile
        }.onFailure { e ->
            Log.e(TAG, "Failed to save crawl memory photo for userId=$userId, crawlId=$crawlId", e)
        }
    }

    suspend fun getPhotos(
        context: Context,
        userId: String,
        crawlId: String
    ): List<File> = withContext(Dispatchers.IO) {
        if (userId.isBlank() || crawlId.isBlank()) return@withContext emptyList()

        val memoryDir = getCrawlMemoryDir(context, userId, crawlId)
        if (!memoryDir.exists() || !memoryDir.isDirectory) return@withContext emptyList()

        memoryDir.listFiles { file ->
            file.isFile && file.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp") && file.length() > 0
        }?.sortedByDescending { it.lastModified() }?.toList().orEmpty()
    }

    suspend fun deletePhoto(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            if (file.exists()) file.delete() else true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete photo at ${file.absolutePath}", e)
            false
        }
    }

    suspend fun deleteCrawlMemories(
        context: Context,
        userId: String,
        crawlId: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (userId.isBlank() || crawlId.isBlank()) return@withContext true
        val memoryDir = getCrawlMemoryDir(context, userId, crawlId)
        if (memoryDir.exists()) {
            memoryDir.deleteRecursively()
        } else true
    }

    private fun getCrawlMemoryDir(context: Context, userId: String, crawlId: String): File {
        val sanitizedUserId = sanitizeFileName(userId)
        val sanitizedCrawlId = sanitizeFileName(crawlId)
        return File(context.filesDir, "crawl_memories/$sanitizedUserId/$sanitizedCrawlId")
    }

    private fun sanitizeFileName(input: String): String {
        return input.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }

    private companion object {
        const val TAG = "CrawlMemoriesRepo"
    }
}
