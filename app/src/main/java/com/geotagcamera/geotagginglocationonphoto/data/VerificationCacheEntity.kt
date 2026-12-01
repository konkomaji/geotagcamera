package com.geotagcamera.geotagginglocationonphoto.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/**
 * Last gallery verification result for one photo, so an unchanged file is not
 * re-read and re-hashed on every gallery open. [fileSize] and [lastModified]
 * (MediaStore DATE_MODIFIED or the document's last-modified, -1 when the
 * provider doesn't say) are the file's fingerprint: if either differs, the
 * cached [status] is stale and the photo is verified again. Schema v3.
 */
@Entity(tableName = "verification_cache")
data class VerificationCacheEntity(
    @PrimaryKey val photoId: Long,
    val fileSize: Long,
    val lastModified: Long,
    /** A gallery TileStatus name. */
    val status: String,
    val checkedAtEpochMs: Long
)

@Dao
interface VerificationCacheDao {
    @Query("SELECT * FROM verification_cache")
    suspend fun getAll(): List<VerificationCacheEntity>

    @Query("SELECT * FROM verification_cache WHERE photoId = :photoId")
    suspend fun get(photoId: Long): VerificationCacheEntity?

    @Upsert
    suspend fun upsert(rows: List<VerificationCacheEntity>)

    @Query("DELETE FROM verification_cache WHERE photoId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Rows whose photo left the index by any route (deleted, cleared, imported over). */
    @Query("DELETE FROM verification_cache WHERE photoId NOT IN (SELECT id FROM photos)")
    suspend fun pruneOrphans()
}
