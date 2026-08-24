package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.*
import com.example.ui.theme.ElectricBluePrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ShareViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ShareViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppContent(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainAppContent(viewModel: ShareViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val localIp by viewModel.localIp.collectAsStateWithLifecycle()
    val networkName by viewModel.networkName.collectAsStateWithLifecycle()
    val files by viewModel.filteredFiles.collectAsStateWithLifecycle()
    val allFiles by viewModel.files.collectAsStateWithLifecycle()
    val selectedFileIds by viewModel.selectedFileIds.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFiles by viewModel.selectedFiles.collectAsStateWithLifecycle()
    val selectedTotalBytes by viewModel.selectedTotalBytes.collectAsStateWithLifecycle()
    val nearbyPeers by viewModel.nearbyPeers.collectAsStateWithLifecycle()
    val transferHistory by viewModel.transferHistory.collectAsStateWithLifecycle()
    val totalSentBytes by viewModel.totalSentBytes.collectAsStateWithLifecycle()
    val totalReceivedBytes by viewModel.totalReceivedBytes.collectAsStateWithLifecycle()
    val transferProgress by viewModel.transferProgress.collectAsStateWithLifecycle()

    // Handle Android Back Press
    BackHandler(enabled = currentScreen != AppScreen.Home) {
        viewModel.navigateTo(AppScreen.Home)
    }

    val isRootTab = currentScreen is AppScreen.Home ||
            currentScreen is AppScreen.FileExplorer ||
            currentScreen is AppScreen.History ||
            currentScreen is AppScreen.WebShare

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (isRootTab) {
                NavigationBar(
                    modifier = Modifier.testTag("main_bottom_nav_bar"),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Home,
                        onClick = { viewModel.navigateTo(AppScreen.Home) },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                        modifier = Modifier.testTag("nav_home")
                    )
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.FileExplorer,
                        onClick = { viewModel.navigateTo(AppScreen.FileExplorer) },
                        icon = { Icon(Icons.Default.Folder, contentDescription = "Files") },
                        label = { Text("Files") },
                        modifier = Modifier.testTag("nav_files")
                    )
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.History,
                        onClick = { viewModel.navigateTo(AppScreen.History) },
                        icon = { Icon(Icons.Default.History, contentDescription = "History") },
                        label = { Text("History") },
                        modifier = Modifier.testTag("nav_history")
                    )
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.WebShare,
                        onClick = { viewModel.startWebShareFlow() },
                        icon = { Icon(Icons.Default.LaptopMac, contentDescription = "Web Share") },
                        label = { Text("Web Share") },
                        modifier = Modifier.testTag("nav_web_share")
                    )
                }
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "ScreenTransition",
            modifier = Modifier.padding(innerPadding)
        ) { screen ->
            when (screen) {
                is AppScreen.Home -> {
                    HomeScreen(
                        localIp = localIp,
                        networkName = networkName,
                        recentTransfers = transferHistory,
                        totalSentBytes = totalSentBytes,
                        totalReceivedBytes = totalReceivedBytes,
                        onSendClicked = {
                            if (selectedFiles.isEmpty()) {
                                viewModel.navigateTo(AppScreen.FileExplorer)
                            } else {
                                viewModel.startSendFlow()
                            }
                        },
                        onReceiveClicked = { viewModel.startReceiveFlow() },
                        onExploreCategory = { category ->
                            viewModel.setCategory(category)
                            viewModel.navigateTo(AppScreen.FileExplorer)
                        },
                        onWebShareClicked = { viewModel.startWebShareFlow() },
                        onViewHistory = { viewModel.navigateTo(AppScreen.History) }
                    )
                }

                is AppScreen.FileExplorer -> {
                    FileExplorerScreen(
                        files = files,
                        allFiles = allFiles,
                        selectedFileIds = selectedFileIds,
                        selectedCategory = selectedCategory,
                        searchQuery = searchQuery,
                        totalSelectedBytes = selectedTotalBytes,
                        onCategoryChanged = { viewModel.setCategory(it) },
                        onSearchChanged = { viewModel.setSearchQuery(it) },
                        onToggleFileSelect = { viewModel.toggleFileSelection(it) },
                        onSelectAllInCategory = { viewModel.selectAllInCategory(it) },
                        onClearSelection = { viewModel.clearSelection() },
                        onCustomFileAdded = { name, size, uri, mime ->
                            viewModel.addCustomFile(name, size, uri, mime)
                        },
                        onSendClicked = { viewModel.startSendFlow() },
                        onBackClicked = { viewModel.navigateTo(AppScreen.Home) }
                    )
                }

                is AppScreen.SendRadar -> {
                    SendFlowScreen(
                        selectedFiles = selectedFiles.ifEmpty { allFiles.take(3) },
                        nearbyPeers = nearbyPeers,
                        localIp = localIp,
                        onPeerSelected = { peer ->
                            viewModel.connectAndTransfer(peer, com.example.data.model.TransferDirection.SENT)
                        },
                        onBackClicked = { viewModel.navigateTo(AppScreen.FileExplorer) }
                    )
                }

                is AppScreen.ReceiveRadar -> {
                    ReceiveFlowScreen(
                        localIp = localIp,
                        networkName = networkName,
                        onAcceptIncoming = { peer ->
                            viewModel.connectAndTransfer(peer, com.example.data.model.TransferDirection.RECEIVED)
                        },
                        onBackClicked = { viewModel.navigateTo(AppScreen.Home) }
                    )
                }

                is AppScreen.ActiveTransfer -> {
                    ActiveTransferScreen(
                        peer = screen.peer,
                        direction = screen.direction,
                        progress = transferProgress,
                        files = if (screen.direction == com.example.data.model.TransferDirection.SENT) {
                            selectedFiles.ifEmpty { allFiles.take(3) }
                        } else {
                            allFiles.take(3)
                        },
                        onCancel = { viewModel.cancelTransfer() },
                        onFinish = {
                            viewModel.clearSelection()
                            viewModel.navigateTo(AppScreen.History)
                        }
                    )
                }

                is AppScreen.History -> {
                    HistoryScreen(
                        historyList = transferHistory,
                        totalSentBytes = totalSentBytes,
                        totalReceivedBytes = totalReceivedBytes,
                        onDeleteTransfer = { viewModel.deleteHistoryItem(it) },
                        onClearAll = { viewModel.clearAllHistory() },
                        onBackClicked = { viewModel.navigateTo(AppScreen.Home) }
                    )
                }

                is AppScreen.WebShare -> {
                    WebShareScreen(
                        localIp = localIp,
                        sharedFiles = selectedFiles.ifEmpty { allFiles.take(4) },
                        onBackClicked = { viewModel.navigateTo(AppScreen.Home) }
                    )
                }
            }
        }
    }
}
