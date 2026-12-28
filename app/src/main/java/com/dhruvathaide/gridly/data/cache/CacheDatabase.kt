package com.dhruvathaide.gridly.data.cache

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Index of a cached response. The body is a file because Room cannot read rows over about 2 MB. */
@Entity(tableName = "cached_response")
data class CachedResponseEntity(
    @PrimaryKey val requestKey: String,
    val sessionKey: Int?,
    val fileName: String,
    val byteCount: Long,
    val fetchedAtMs: Long
)

/** A session the user has opened, listed in History as recently viewed. */
@Entity(tableName = "opened_session")
data class OpenedSessionEntity(
    @PrimaryKey val sessionKey: Int,
    val meetingKey: Int,
    val sessionName: String,
    val sessionType: String,
    val location: String?,
    val countryName: String?,
    val circuitShortName: String?,
    val circuitKey: Int?,
    val dateStart: String,
    val dateEnd: String,
    val gmtOffset: String?,
    val year: Int,
    val lastOpenedAtMs: Long
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cached_response WHERE requestKey = :requestKey")
    suspend fun find(requestKey: String): CachedResponseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CachedResponseEntity)

    @Query("DELETE FROM cached_response WHERE requestKey = :requestKey")
    suspend fun delete(requestKey: String)

    @Query("SELECT COALESCE(SUM(byteCount), 0) FROM cached_response")
    suspend fun totalBytes(): Long

    @Query("SELECT * FROM cached_response ORDER BY fetchedAtMs ASC LIMIT :limit")
    suspend fun oldest(limit: Int): List<CachedResponseEntity>

    @Query("DELETE FROM cached_response")
    suspend fun deleteAll()
}

@Dao
interface OpenedSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: OpenedSessionEntity)

    @Query("SELECT * FROM opened_session ORDER BY lastOpenedAtMs DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<OpenedSessionEntity>>

    @Query("DELETE FROM opened_session")
    suspend fun deleteAll()
}

@Database(entities = [CachedResponseEntity::class, OpenedSessionEntity::class], version = 1, exportSchema = false)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun openedSessionDao(): OpenedSessionDao
}

fun createCacheDatabase(context: Context): CacheDatabase =
    Room.databaseBuilder(context.applicationContext, CacheDatabase::class.java, "gridly_cache.db").build()
