package com.qrify.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Database(entities = [QrRecord::class], version = 1, exportSchema = true)
abstract class QrifyDatabase : RoomDatabase() {
    abstract fun recordDao(): QrRecordDao

    companion object {
        @Volatile private var instance: QrifyDatabase? = null

        fun get(context: Context): QrifyDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                QrifyDatabase::class.java,
                "qrify-local.db"
            ).build().also { instance = it }
        }
    }
}

class QrRepository(private val dao: QrRecordDao) {
    val records: Flow<List<QrRecord>> = dao.observeAll()
    val favourites: Flow<List<QrRecord>> = dao.observeFavourites()

    suspend fun save(title: String, content: String, kind: String, format: String) {
        if (content.isBlank()) return
        dao.insert(QrRecord(title = title.take(120), content = content.take(8_000), kind = kind, format = format))
    }

    suspend fun favourite(id: Long, value: Boolean) = dao.setFavourite(id, value)
    suspend fun delete(id: Long) = dao.deleteById(id)
    suspend fun clear() = dao.deleteAll()
}
