package com.qrify.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomHistoryTest {
    private lateinit var database: QrifyDatabase
    private lateinit var dao: QrRecordDao

    @Before fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, QrifyDatabase::class.java).allowMainThreadQueries().build()
        dao = database.recordDao()
    }

    @After fun closeDb() { database.close() }

    @Test fun savesFavouritesAndDeletesLocalRecords() = runBlocking {
        val id = dao.insert(QrRecord(title = "Example", content = "https://example.com", kind = "scan", format = "QR"))
        dao.setFavourite(id, true)
        val all = dao.observeAll().first()
        assertEquals(1, all.size)
        assertEquals(true, all.first().favourite)
        dao.deleteById(id)
        assertEquals(0, dao.observeAll().first().size)
    }
}
