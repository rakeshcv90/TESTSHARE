package com.example.data.model

data class TransferProgress(
    val currentFileIndex: Int = 0,
    val totalFiles: Int = 0,
    val currentFileName: String = "",
    val currentFileSize: Long = 0L,
    val currentFileBytesTransferred: Long = 0L,
    val totalBytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val currentSpeedMbPerSec: Double = 0.0,
    val etaSeconds: Int = 0,
    val status: TransferStatus = TransferStatus.IN_PROGRESS,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false
) {
    val overallProgressFraction: Float
        get() = if (totalBytes > 0) {
            (totalBytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val currentFileProgressFraction: Float
        get() = if (currentFileSize > 0) {
            (currentFileBytesTransferred.toFloat() / currentFileSize.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}
