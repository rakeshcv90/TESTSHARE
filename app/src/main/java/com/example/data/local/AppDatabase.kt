package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.FileType
import com.example.data.model.TransferDirection
import com.example.data.model.TransferItemEntity
import com.example.data.model.TransferStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [TransferItemEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transferDao(): TransferDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "shareflow_database"
                )
                .addCallback(DatabaseCallback(scope))
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialHistory(database.transferDao())
                    }
                }
            }
        }

        private suspend fun populateInitialHistory(dao: TransferDao) {
            val now = System.currentTimeMillis()
            val sampleHistory = listOf(
                TransferItemEntity(
                    fileName = "Camera_20260823_184200.mp4",
                    fileSize = 48200000L,
                    fileType = FileType.VIDEO,
                    direction = TransferDirection.SENT,
                    status = TransferStatus.COMPLETED,
                    timestamp = now - 3600000 * 2,
                    speedMbPerSec = 42.5,
                    peerName = "Galaxy S24 Ultra",
                    peerIp = "192.168.1.42"
                ),
                TransferItemEntity(
                    fileName = "Project_Presentation_Final.pdf",
                    fileSize = 14500000L,
                    fileType = FileType.DOCUMENT,
                    direction = TransferDirection.RECEIVED,
                    status = TransferStatus.COMPLETED,
                    timestamp = now - 3600000 * 5,
                    speedMbPerSec = 31.8,
                    peerName = "MacBook Pro M3",
                    peerIp = "192.168.1.18"
                ),
                TransferItemEntity(
                    fileName = "Acoustic_Guitar_Vibes.mp3",
                    fileSize = 8700000L,
                    fileType = FileType.MUSIC,
                    direction = TransferDirection.RECEIVED,
                    status = TransferStatus.COMPLETED,
                    timestamp = now - 3600000 * 24,
                    speedMbPerSec = 28.4,
                    peerName = "Pixel 9 Pro",
                    peerIp = "192.168.1.33"
                ),
                TransferItemEntity(
                    fileName = "DesignAssets_v3.zip",
                    fileSize = 125000000L,
                    fileType = FileType.ARCHIVE,
                    direction = TransferDirection.SENT,
                    status = TransferStatus.COMPLETED,
                    timestamp = now - 3600000 * 48,
                    speedMbPerSec = 45.0,
                    peerName = "Desktop-Office",
                    peerIp = "192.168.1.100"
                )
            )
            dao.insertTransfers(sampleHistory)
        }
    }
}
