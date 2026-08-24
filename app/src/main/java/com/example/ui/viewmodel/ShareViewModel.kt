package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.TransferRepository
import com.example.data.model.*
import com.example.network.NetworkHelper
import com.example.network.ShareHttpServer
import com.example.network.TransferEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

sealed class AppScreen {
    data object Home : AppScreen()
    data object FileExplorer : AppScreen()
    data object SendRadar : AppScreen()
    data object ReceiveRadar : AppScreen()
    data class ActiveTransfer(val peer: PeerDevice, val direction: TransferDirection) : AppScreen()
    data object History : AppScreen()
    data object WebShare : AppScreen()
}

class ShareViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TransferRepository
    private val transferEngine: TransferEngine
    private var httpServer: ShareHttpServer? = null

    init {
        val db = AppDatabase.getDatabase(application, viewModelScope)
        repository = TransferRepository(db.transferDao())
        transferEngine = TransferEngine(application, viewModelScope)
    }

    // Repository Flows
    val transferHistory: StateFlow<List<TransferItemEntity>> = repository.allTransfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSentBytes: StateFlow<Long> = repository.totalSentBytes
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val totalReceivedBytes: StateFlow<Long> = repository.totalReceivedBytes
        .map { it ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val transferProgress: StateFlow<TransferProgress> = transferEngine.transferProgress

    // Navigation & Screen State
    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    // File Selection & Catalog
    private val _files = MutableStateFlow<List<ShareFile>>(createDefaultFiles())
    val files: StateFlow<List<ShareFile>> = _files.asStateFlow()

    private val _selectedFileIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedFileIds: StateFlow<Set<String>> = _selectedFileIds.asStateFlow()

    private val _selectedCategory = MutableStateFlow<FileType?>(null)
    val selectedCategory: StateFlow<FileType?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Network State
    private val _localIp = MutableStateFlow(NetworkHelper.getLocalIpAddress())
    val localIp: StateFlow<String> = _localIp.asStateFlow()

    private val _networkName = MutableStateFlow("Wi-Fi Connected")
    val networkName: StateFlow<String> = _networkName.asStateFlow()

    // Nearby Peers
    private val _nearbyPeers = MutableStateFlow<List<PeerDevice>>(createSamplePeers())
    val nearbyPeers: StateFlow<List<PeerDevice>> = _nearbyPeers.asStateFlow()

    // Computed filtered files
    val filteredFiles: StateFlow<List<ShareFile>> = combine(
        _files,
        _selectedCategory,
        _searchQuery
    ) { allFiles, category, query ->
        allFiles.filter { file ->
            val matchesCategory = category == null || file.fileType == category
            val matchesQuery = query.isEmpty() || file.name.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedFiles: StateFlow<List<ShareFile>> = combine(_files, _selectedFileIds) { allFiles, ids ->
        allFiles.filter { ids.contains(it.id) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedTotalBytes: StateFlow<Long> = selectedFiles.map { list ->
        list.sumOf { it.sizeBytes }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    init {
        refreshNetworkInfo()
    }

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun setCategory(category: FileType?) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleFileSelection(fileId: String) {
        val current = _selectedFileIds.value.toMutableSet()
        if (current.contains(fileId)) {
            current.remove(fileId)
        } else {
            current.add(fileId)
        }
        _selectedFileIds.value = current
    }

    fun selectAllInCategory(category: FileType?) {
        val targetFiles = _files.value.filter { category == null || it.fileType == category }
        val current = _selectedFileIds.value.toMutableSet()
        val allTargetIds = targetFiles.map { it.id }.toSet()
        if (current.containsAll(allTargetIds)) {
            current.removeAll(allTargetIds)
        } else {
            current.addAll(allTargetIds)
        }
        _selectedFileIds.value = current
    }

    fun clearSelection() {
        _selectedFileIds.value = emptySet()
    }

    fun addCustomFile(name: String, size: Long, uri: Uri?, mimeType: String = "*/*") {
        val detectedType = when {
            name.endsWith(".apk", ignoreCase = true) -> FileType.APP
            name.endsWith(".jpg", ignoreCase = true) || name.endsWith(".png", ignoreCase = true) || name.endsWith(".jpeg", ignoreCase = true) -> FileType.PHOTO
            name.endsWith(".mp4", ignoreCase = true) || name.endsWith(".mkv", ignoreCase = true) || name.endsWith(".mov", ignoreCase = true) -> FileType.VIDEO
            name.endsWith(".mp3", ignoreCase = true) || name.endsWith(".wav", ignoreCase = true) || name.endsWith(".flac", ignoreCase = true) -> FileType.MUSIC
            name.endsWith(".zip", ignoreCase = true) || name.endsWith(".rar", ignoreCase = true) || name.endsWith(".7z", ignoreCase = true) -> FileType.ARCHIVE
            else -> FileType.DOCUMENT
        }

        val newFile = ShareFile(
            id = UUID.randomUUID().toString(),
            name = name,
            uriString = uri?.toString(),
            sizeBytes = if (size > 0) size else 5_240_000L,
            fileType = detectedType,
            mimeType = mimeType,
            dateModified = System.currentTimeMillis()
        )

        _files.value = listOf(newFile) + _files.value
        toggleFileSelection(newFile.id)
    }

    fun refreshNetworkInfo() {
        _localIp.value = NetworkHelper.getLocalIpAddress()
        val (name, _) = NetworkHelper.getNetworkInfo(getApplication())
        _networkName.value = name
    }

    fun startSendFlow() {
        refreshNetworkInfo()
        val filesToSend = selectedFiles.value
        if (filesToSend.isEmpty()) return

        // Start local HTTP server so other peers and web browsers can connect
        if (httpServer == null) {
            httpServer = ShareHttpServer(
                context = getApplication(),
                port = 8888,
                onFileUploaded = { name, size ->
                    viewModelScope.launch {
                        repository.insertTransfer(
                            TransferItemEntity(
                                fileName = name,
                                fileSize = size,
                                fileType = FileType.DOCUMENT,
                                direction = TransferDirection.RECEIVED,
                                status = TransferStatus.COMPLETED,
                                speedMbPerSec = 35.0,
                                peerName = "Web Client"
                            )
                        )
                    }
                }
            )
        }
        httpServer?.start(filesToSend, viewModelScope)
        _currentScreen.value = AppScreen.SendRadar
    }

    fun startReceiveFlow() {
        refreshNetworkInfo()
        _currentScreen.value = AppScreen.ReceiveRadar
    }

    fun startWebShareFlow() {
        refreshNetworkInfo()
        val filesToSend = selectedFiles.value.ifEmpty { _files.value.take(4) }
        if (httpServer == null) {
            httpServer = ShareHttpServer(getApplication(), 8888)
        }
        httpServer?.start(filesToSend, viewModelScope)
        _currentScreen.value = AppScreen.WebShare
    }

    fun connectAndTransfer(peer: PeerDevice, direction: TransferDirection = TransferDirection.SENT) {
        val filesToTransfer = if (direction == TransferDirection.SENT) {
            selectedFiles.value.ifEmpty { _files.value.take(3) }
        } else {
            // In receive mode, receive peer's files
            createSampleIncomingFiles(peer)
        }

        _currentScreen.value = AppScreen.ActiveTransfer(peer, direction)

        transferEngine.startTransfer(
            direction = direction,
            files = filesToTransfer,
            peer = peer,
            onFileFinished = { transferItem ->
                viewModelScope.launch(Dispatchers.IO) {
                    repository.insertTransfer(transferItem)
                }
            },
            onSessionComplete = {
                // Session completed
            }
        )
    }

    fun cancelTransfer() {
        transferEngine.cancelTransfer()
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearHistory()
        }
    }

    override fun onCleared() {
        super.onCleared()
        httpServer?.stop()
    }

    private fun createDefaultFiles(): List<ShareFile> {
        return listOf(
            // Apps
            ShareFile("app_1", "VideoEditor_Pro_v4.2.apk", "", null, 48_500_000L, FileType.APP, "application/vnd.android.package-archive"),
            ShareFile("app_2", "RetroGame_Emulator.apk", "", null, 24_200_000L, FileType.APP, "application/vnd.android.package-archive"),
            ShareFile("app_3", "VoiceRecorder_Studio.apk", "", null, 12_800_000L, FileType.APP, "application/vnd.android.package-archive"),
            ShareFile("app_4", "OfficeDocs_Viewer.apk", "", null, 62_100_000L, FileType.APP, "application/vnd.android.package-archive"),

            // Photos
            ShareFile("photo_1", "IMG_Sunset_Beach_4K.jpg", "", null, 6_800_000L, FileType.PHOTO, "image/jpeg"),
            ShareFile("photo_2", "Portrait_Nature_Hike.jpg", "", null, 8_400_000L, FileType.PHOTO, "image/jpeg"),
            ShareFile("photo_3", "Design_Mockup_2026.png", "", null, 4_100_000L, FileType.PHOTO, "image/png"),
            ShareFile("photo_4", "Architecture_Night_City.jpg", "", null, 11_200_000L, FileType.PHOTO, "image/jpeg"),

            // Videos
            ShareFile("video_1", "Drone_Cinematic_4K_Reel.mp4", "", null, 142_000_000L, FileType.VIDEO, "video/mp4"),
            ShareFile("video_2", "Vacation_Trip_Highlights.mp4", "", null, 85_600_000L, FileType.VIDEO, "video/mp4"),
            ShareFile("video_3", "Tutorial_Mobile_Dev_Mastery.mp4", "", null, 210_000_000L, FileType.VIDEO, "video/mp4"),

            // Music
            ShareFile("music_1", "Cyberpunk_Synthwave_Night.mp3", "", null, 9_200_000L, FileType.MUSIC, "audio/mpeg"),
            ShareFile("music_2", "LoFi_Chill_Beats_Study.mp3", "", null, 7_600_000L, FileType.MUSIC, "audio/mpeg"),
            ShareFile("music_3", "Acoustic_Guitar_Session.flac", "", null, 32_400_000L, FileType.MUSIC, "audio/flac"),

            // Documents
            ShareFile("doc_1", "Annual_Financial_Report_2026.pdf", "", null, 18_900_000L, FileType.DOCUMENT, "application/pdf"),
            ShareFile("doc_2", "System_Architecture_Specs.pdf", "", null, 5_400_000L, FileType.DOCUMENT, "application/pdf"),
            ShareFile("doc_3", "Presentation_SlideDeck.pdf", "", null, 22_100_000L, FileType.DOCUMENT, "application/pdf"),

            // Archives
            ShareFile("zip_1", "Project_SourceCode_Backup.zip", "", null, 74_500_000L, FileType.ARCHIVE, "application/zip"),
            ShareFile("zip_2", "Raw_Camera_Photos_Bundle.zip", "", null, 186_000_000L, FileType.ARCHIVE, "application/zip")
        )
    }

    private fun createSamplePeers(): List<PeerDevice> {
        return listOf(
            PeerDevice("peer_1", "Galaxy S24 Ultra", "192.168.1.42", 8888, 0xFF00C6FF, "Samsung Phone", 98),
            PeerDevice("peer_2", "Pixel 9 Pro", "192.168.1.33", 8888, 0xFF00E676, "Google Pixel", 92),
            PeerDevice("peer_3", "MacBook Pro M3", "192.168.1.18", 8888, 0xFFFF9100, "Apple Mac", 85),
            PeerDevice("peer_4", "Windows Desktop", "192.168.1.100", 8888, 0xFF7C4DFF, "Windows PC", 79)
        )
    }

    private fun createSampleIncomingFiles(peer: PeerDevice): List<ShareFile> {
        return listOf(
            ShareFile("inc_1", "SharedFrom_${peer.name.replace(" ", "_")}_4K.mp4", "", null, 98_000_000L, FileType.VIDEO, "video/mp4"),
            ShareFile("inc_2", "Meeting_Recordings_Audio.mp3", "", null, 14_200_000L, FileType.MUSIC, "audio/mpeg"),
            ShareFile("inc_3", "Project_Proposal_Complete.pdf", "", null, 8_600_000L, FileType.DOCUMENT, "application/pdf")
        )
    }
}
