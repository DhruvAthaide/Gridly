package com.dhruvathaide.gridly.data.cache

import android.database.sqlite.SQLiteException
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Instant

data class StoredResponse(val body: String, val fetchedAt: Instant)

/** Where raw responses are kept so finished sessions open without a network. */
interface ResponseStore {
    suspend fun read(requestKey: String): StoredResponse?
    suspend fun write(requestKey: String, sessionKey: Int?, body: String, fetchedAt: Instant)
    suspend fun totalBytes(): Long
    suspend fun clear()
}

private const val TAG = "ResponseStore"
private const val EVICTION_BATCH = 20

class DiskResponseStore(
    private val directory: File,
    private val dao: CacheDao,
    private val maxBytes: Long
) : ResponseStore {

    override suspend fun read(requestKey: String): StoredResponse? = storage("read key=$requestKey") {
        val entry: CachedResponseEntity = dao.find(requestKey) ?: return@storage null
        try {
            StoredResponse(File(directory, entry.fileName).readText(), Instant.ofEpochMilli(entry.fetchedAtMs))
        } catch (e: FileNotFoundException) {
            // The system may delete files; the index entry is then stale.
            Log.w(TAG, "cache_file_missing key=$requestKey", e)
            dao.delete(requestKey)
            null
        }
    }

    override suspend fun write(requestKey: String, sessionKey: Int?, body: String, fetchedAt: Instant) {
        storage("write key=$requestKey") {
            directory.mkdirs()
            val fileName: String = hash(requestKey)
            val temporary = File(directory, "$fileName.tmp")
            temporary.writeText(body)
            val target = File(directory, fileName)
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            dao.upsert(CachedResponseEntity(requestKey, sessionKey, fileName, target.length(), fetchedAt.toEpochMilli()))
            evictOldest()
        }
    }

    override suspend fun totalBytes(): Long = storage("size") { dao.totalBytes() }

    override suspend fun clear() {
        storage("clear") {
            dao.deleteAll()
            directory.listFiles()?.forEach { it.delete() }
        }
    }

    /** A full disk surfaces from the database as SQLiteException; callers handle IOException. */
    private suspend fun <T> storage(what: String, block: suspend () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: SQLiteException) {
            throw IOException("Cache $what failed: ${e.message}", e)
        }
    }

    private suspend fun evictOldest() {
        while (dao.totalBytes() > maxBytes) {
            val victims: List<CachedResponseEntity> = dao.evictable(EVICTION_BATCH)
            if (victims.isEmpty()) return
            victims.forEach {
                File(directory, it.fileName).delete()
                dao.delete(it.requestKey)
            }
        }
    }

    private fun hash(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
}
