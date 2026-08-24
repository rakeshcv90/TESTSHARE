package com.example.data.model

enum class FileType(val displayName: String, val extension: String) {
    APP("Apps", "apk"),
    PHOTO("Photos", "jpg"),
    VIDEO("Videos", "mp4"),
    MUSIC("Music", "mp3"),
    DOCUMENT("Documents", "pdf"),
    ARCHIVE("Archives", "zip")
}

data class ShareFile(
    val id: String,
    val name: String,
    val path: String = "",
    val uriString: String? = null,
    val sizeBytes: Long,
    val fileType: FileType,
    val mimeType: String = "*/*",
    val dateModified: Long = System.currentTimeMillis(),
    val appPackageName: String? = null,
    val isSelected: Boolean = false
) {
    val formattedSize: String
        get() = formatFileSize(sizeBytes)

    companion object {
        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0) return "0 B"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format("%.2f GB", gb)
                mb >= 1.0 -> String.format("%.1f MB", mb)
                kb >= 1.0 -> String.format("%.1f KB", kb)
                else -> "$bytes B"
            }
        }
    }
}
