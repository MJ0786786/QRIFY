package com.qrify.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "qr_records",
    indices = [Index(value = ["createdAt"]), Index(value = ["kind"])]
)
data class QrRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val kind: String,
    val format: String,
    val createdAt: Long = System.currentTimeMillis(),
    val favourite: Boolean = false
)

@Dao
interface QrRecordDao {
    @Query("SELECT * FROM qr_records ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<QrRecord>>

    @Query("SELECT * FROM qr_records WHERE favourite = 1 ORDER BY createdAt DESC")
    fun observeFavourites(): Flow<List<QrRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: QrRecord): Long

    @Query("UPDATE qr_records SET favourite = :favourite WHERE id = :id")
    suspend fun setFavourite(id: Long, favourite: Boolean)

    @Query("DELETE FROM qr_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM qr_records")
    suspend fun deleteAll()
}
