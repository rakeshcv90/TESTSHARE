package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransferDirection {
    SENT,
    RECEIVED
}

enum class TransferStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Entity(tableName = "transfer_history")
data class TransferItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fileName: String,
    val fileSize: Long,
    val fileType: FileType,
    val direction: TransferDirection,
    val status: TransferStatus,
    val timestamp: Long = System.currentTimeMillis(),
    val speedMbPerSec: Double = 0.0,
    val peerName: String = "Nearby Device",
    val peerIp: String = "192.168.1.1",
    val localFilePath: String? = null
) {
    val formattedSize: String
        get() = ShareFile.formatFileSize(fileSize)
}
