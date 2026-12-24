package com.geotagcamera.geotagginglocationonphoto.data

import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoDao {
    @Insert
    suspend fun insert(photo: PhotoEntity): Long

    /** The gallery's list, see [PhotoQuery]. Newest first. */
    @RawQuery(observedEntities = [PhotoEntity::class, ProjectEntity::class])
    fun observe(query: SupportSQLiteQuery): Flow<List<PhotoEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM photos)")
    fun observeHasAny(): Flow<Boolean>

    @Query("SELECT filePath FROM photos ORDER BY capturedAtEpochMs DESC LIMIT 1")
    fun observeLatestPath(): Flow<String?>

    @Query("SELECT * FROM photos WHERE id = :id")
    suspend fun getById(id: Long): PhotoEntity?

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM photos WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM photos")
    suspend fun deleteAll()

    @Query("SELECT * FROM photos WHERE projectId = :projectId ORDER BY capturedAtEpochMs ASC")
    suspend fun getForProject(projectId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE id IN (:ids) ORDER BY capturedAtEpochMs ASC")
    suspend fun getByIds(ids: List<Long>): List<PhotoEntity>

    @Query("SELECT COUNT(*) FROM photos WHERE sha256Hash = :hash")
    suspend fun countBySha(hash: String): Int

    @Query("UPDATE photos SET laterNote = :note, laterNoteAtEpochMs = :atEpochMs WHERE id = :id")
    suspend fun setLaterNote(id: Long, note: String?, atEpochMs: Long?)

    @Query("UPDATE photos SET projectId = :projectId WHERE id IN (:ids)")
    suspend fun moveToProject(ids: List<Long>, projectId: Long?)
}
