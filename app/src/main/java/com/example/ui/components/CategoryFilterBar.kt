package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileType

data class CategoryItem(
    val type: FileType?,
    val label: String,
    val icon: ImageVector,
    val count: Int
)

@Composable
fun CategoryFilterBar(
    selectedCategory: FileType?,
    onSelectCategory: (FileType?) -> Unit,
    countsMap: Map<FileType?, Int>,
    modifier: Modifier = Modifier
) {
    val categories = listOf(
        CategoryItem(null, "All Files", Icons.Default.AllInclusive, countsMap[null] ?: 0),
        CategoryItem(FileType.APP, "Apps", Icons.Default.Android, countsMap[FileType.APP] ?: 0),
        CategoryItem(FileType.PHOTO, "Photos", Icons.Default.PhotoLibrary, countsMap[FileType.PHOTO] ?: 0),
        CategoryItem(FileType.VIDEO, "Videos", Icons.Default.VideoLibrary, countsMap[FileType.VIDEO] ?: 0),
        CategoryItem(FileType.MUSIC, "Music", Icons.Default.LibraryMusic, countsMap[FileType.MUSIC] ?: 0),
        CategoryItem(FileType.DOCUMENT, "Docs", Icons.Default.Article, countsMap[FileType.DOCUMENT] ?: 0)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        categories.forEach { item ->
            val isSelected = (selectedCategory == item.type)
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCategory(item.type) },
                label = {
                    Text(
                        text = "${item.label} (${item.count})",
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(16.dp)
                    )
                },
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("filter_chip_${item.label.lowercase().replace(" ", "_")}")
            )
        }
    }
}
