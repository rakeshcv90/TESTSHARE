package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileType
import com.example.data.model.ShareFile
import com.example.ui.components.BottomSelectionBar
import com.example.ui.components.CategoryFilterBar
import com.example.ui.components.FileItemCard
import com.example.ui.theme.ElectricBluePrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileExplorerScreen(
    files: List<ShareFile>,
    allFiles: List<ShareFile>,
    selectedFileIds: Set<String>,
    selectedCategory: FileType?,
    searchQuery: String,
    totalSelectedBytes: Long,
    onCategoryChanged: (FileType?) -> Unit,
    onSearchChanged: (String) -> Unit,
    onToggleFileSelect: (String) -> Unit,
    onSelectAllInCategory: (FileType?) -> Unit,
    onClearSelection: () -> Unit,
    onCustomFileAdded: (name: String, size: Long, uri: Uri?, mime: String) -> Unit,
    onSendClicked: () -> Unit,
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // System Document Picker Launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        uris.forEach { uri ->
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            val nameIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.SIZE)
            var fileName = "Custom_File_${System.currentTimeMillis()}"
            var fileSize = 4_500_000L

            if (cursor != null && cursor.moveToFirst()) {
                if (nameIndex != null && nameIndex >= 0) {
                    fileName = cursor.getString(nameIndex) ?: fileName
                }
                if (sizeIndex != null && sizeIndex >= 0) {
                    fileSize = cursor.getLong(sizeIndex)
                }
                cursor.close()
            }
            val mimeType = context.contentResolver.getType(uri) ?: "*/*"
            onCustomFileAdded(fileName, fileSize, uri, mimeType)
        }
    }

    // Counts Map for category filter bar
    val countsMap = remember(allFiles) {
        val map = mutableMapOf<FileType?, Int>()
        map[null] = allFiles.size
        FileType.entries.forEach { type ->
            map[type] = allFiles.count { it.fileType == type }
        }
        map
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Top App Bar
            TopAppBar(
                title = {
                    Text(
                        text = "Select Files to Send",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClicked,
                        modifier = Modifier.testTag("file_explorer_back_button")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // System Picker Button
                    IconButton(
                        onClick = { filePickerLauncher.launch("*/*") },
                        modifier = Modifier.testTag("add_custom_files_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddCircleOutline,
                            contentDescription = "Pick from Device Storage",
                            tint = ElectricBluePrimary
                        )
                    }

                    // Select All Toggle
                    IconButton(
                        onClick = { onSelectAllInCategory(selectedCategory) },
                        modifier = Modifier.testTag("select_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SelectAll,
                            contentDescription = "Select All"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )

            // Search Box
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("search_files_input"),
                placeholder = { Text("Search apps, videos, music, files...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChanged("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            // Category Chips
            CategoryFilterBar(
                selectedCategory = selectedCategory,
                onSelectCategory = onCategoryChanged,
                countsMap = countsMap
            )

            Spacer(modifier = Modifier.height(4.dp))

            // File List
            if (files.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No files found in this category",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(files, key = { it.id }) { file ->
                        val isSelected = selectedFileIds.contains(file.id)
                        FileItemCard(
                            file = file,
                            isSelected = isSelected,
                            onToggleSelect = { onToggleFileSelect(file.id) }
                        )
                    }
                }
            }
        }

        // Floating Bottom Selection Bar
        BottomSelectionBar(
            selectedCount = selectedFileIds.size,
            totalSizeBytes = totalSelectedBytes,
            onSendClicked = onSendClicked,
            onClearSelection = onClearSelection,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
