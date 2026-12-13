package com.lazzy.gallery.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.TextFields
import com.lazzy.gallery.data.FaceDetectionHelper
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lazzy.gallery.ui.components.MediaGridThumbnail
import com.lazzy.gallery.ui.viewmodel.MediaViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    viewModel: MediaViewModel,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onMediaClick: (Long) -> Unit,
    onPersonClick: (Long, String) -> Unit = { _, _ -> },
    onNavigateToPeople: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var isSearchActive by remember { mutableStateOf(false) }
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    val mediaItems by viewModel.mediaItems.collectAsState()
    val ocrStatus by viewModel.ocrStatus.collectAsState()
    val persons by viewModel.persons.collectAsState()
    val isScanningFaces by viewModel.isScanningFaces.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadOcrStatus()
        viewModel.scanFaces()
    }

    val isSearchActiveOrNotEmpty = isSearchActive || searchQuery.isNotEmpty() || selectedCategory != "All"

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            focusRequester.requestFocus()
        }
    }

    val filteredItems = remember(searchQuery, selectedCategory, mediaItems) {
        var list = mediaItems

        if (selectedCategory != "All") {
            list = list.filter { item ->
                when (selectedCategory) {
                    "Documents & Receipts", "Documents" -> {
                        val text = ((item.ocrText ?: "") + " " + item.displayName + " " + item.albumName).lowercase()
                        text.contains("receipt") || text.contains("invoice") || text.contains("total") ||
                                text.contains("document") || text.contains("id") || text.contains("card") || text.contains("bill")
                    }
                    "Screenshots" -> item.albumName.contains("screenshot", ignoreCase = true) || item.displayName.contains("screenshot", ignoreCase = true)
                    "Pets" -> {
                        val text = ((item.ocrText ?: "") + " " + item.displayName + " " + item.albumName).lowercase()
                        text.contains("dog") || text.contains("cat") || text.contains("pet") || text.contains("animal") || text.contains("puppy") || text.contains("kitten")
                    }
                    "Food" -> {
                        val text = ((item.ocrText ?: "") + " " + item.displayName + " " + item.albumName).lowercase()
                        text.contains("food") || text.contains("restaurant") || text.contains("menu") || text.contains("cafe") || text.contains("dish") || text.contains("meal")
                    }
                    "Nature" -> {
                        val text = ((item.ocrText ?: "") + " " + item.displayName + " " + item.albumName).lowercase()
                        text.contains("nature") || text.contains("sunset") || text.contains("mountain") || text.contains("beach") || text.contains("forest") || text.contains("sky")
                    }
                    "Selfies" -> item.width > 0 && item.height > 0 && item.height > item.width * 1.3
                    "Has Text" -> !item.ocrText.isNullOrBlank()
                    "Videos" -> item.isVideo
                    else -> FaceDetectionHelper.categorizeMedia(item) == selectedCategory
                }
            }
        }

        if (searchQuery.isBlank()) {
            list
        } else {
            list.filter { item ->
                item.displayName.contains(searchQuery, ignoreCase = true) ||
                        item.albumName.contains(searchQuery, ignoreCase = true) ||
                        item.mimeType.contains(searchQuery, ignoreCase = true) ||
                        (item.ocrText?.contains(searchQuery, ignoreCase = true) == true)
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val headerBackground = primaryColor.copy(alpha = 0.22f).compositeOver(MaterialTheme.colorScheme.background)

    val animatedHorizontalPadding by animateDpAsState(
        targetValue = if (isSearchActiveOrNotEmpty) 8.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f),
        label = "HorizontalPaddingAnim"
    )

    val animatedTopPadding by animateDpAsState(
        targetValue = if (isSearchActiveOrNotEmpty) 4.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f),
        label = "TopPaddingAnim"
    )

    val animatedCornerRadius by animateDpAsState(
        targetValue = if (isSearchActiveOrNotEmpty) 16.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 300f),
        label = "CornerRadiusAnim"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Search",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = headerBackground,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = headerBackground
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = animatedHorizontalPadding)
                        .padding(top = animatedTopPadding)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            if (it.isNotEmpty()) isSearchActive = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    isSearchActive = true
                                }
                            },
                        placeholder = { Text("Search photos, text and more...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Search"
                            )
                        },
                        trailingIcon = {
                            if (isSearchActiveOrNotEmpty) {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    isSearchActive = false
                                    focusManager.clearFocus()
                                }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear and close search"
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(animatedCornerRadius),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f)
                        )
                    )
                }

                val categories = listOf("All", "Pets", "Food", "Documents & Receipts", "Nature", "Screenshots", "Has Text", "Videos")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = animatedHorizontalPadding),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) {
                    items(categories) { category ->
                        val isSelected = selectedCategory == category
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = if (isSelected) "All" else category },
                            label = {
                                Text(
                                    text = category,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = Color.Transparent,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                ) {
                    if (searchQuery.isBlank() && selectedCategory == "All") {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 16.dp)
                            .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (persons.isNotEmpty() || isScanningFaces) {
                            Column(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onNavigateToPeople() },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "People & Faces",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "See all →",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                if (isScanningFaces && persons.isEmpty()) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)))
                                } else {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(persons, key = { it.personId }) { person ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.clickable {
                                                    onPersonClick(person.personId, person.name)
                                                }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(72.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    AsyncImage(
                                                        model = person.coverUriString,
                                                        contentDescription = person.name,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = person.name,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${person.faceCount} photos",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                            }
                        }

                        Text(
                            text = "AI Smart Categories",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SmartCategorySpecs.chunked(2).forEach { rowSpecs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowSpecs.forEach { spec ->
                                        val bgColor = if (isDarkMode) spec.darkBg else spec.lightBg
                                        val textColor = if (isDarkMode) spec.darkText else spec.lightText
                                        Surface(
                                            onClick = { selectedCategory = if (spec.title == "Documents") "Documents & Receipts" else spec.title },
                                            shape = RoundedCornerShape(22.dp),
                                            color = bgColor,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(95.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = spec.title,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = textColor
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(textColor.copy(alpha = 0.18f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = spec.icon,
                                                        contentDescription = spec.title,
                                                        tint = textColor,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDarkMode) Color(0xFF1E2638) else Color(0xFFEEF2FF)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.TextFields,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Photo Text Search (OCR)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (ocrStatus.isScanning) {
                                        "Scanning photos for text: ${ocrStatus.indexedCount} / ${ocrStatus.totalCount}"
                                    } else if (ocrStatus.indexedCount > 0) {
                                        "${ocrStatus.indexedCount} photos indexed for text search"
                                    } else {
                                        "Scan images to search text inside screenshots, documents & receipts"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )

                                if (ocrStatus.isScanning) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LinearProgressIndicator(
                                        progress = {
                                            if (ocrStatus.totalCount > 0) ocrStatus.indexedCount.toFloat() / ocrStatus.totalCount else 0f
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { viewModel.startOcrIndexing() },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (ocrStatus.indexedCount > 0) "Re-index" else "Index Photos")
                                        }
                                        if (ocrStatus.indexedCount > 0) {
                                            OutlinedButton(
                                                onClick = { viewModel.clearOcrIndexing() },
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Clear Data")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        val duplicateStatus by viewModel.duplicateStatus.collectAsState()

                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDarkMode) Color(0xFF132E2B) else Color(0xFFE6FFFA)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CopyAll,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Duplicate Photo Finder (Rust Native)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (duplicateStatus.isScanning) {
                                        "Scanning for duplicates: ${duplicateStatus.scannedCount} / ${duplicateStatus.totalCount}"
                                    } else if (duplicateStatus.duplicateGroups.isNotEmpty()) {
                                        val totalDuplicates = duplicateStatus.duplicateGroups.sumOf { it.size - 1 }
                                        "Found $totalDuplicates duplicate photos in ${duplicateStatus.duplicateGroups.size} groups"
                                    } else {
                                        "Scan library for duplicate and similar photos using Rust perceptual hashing"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )

                                if (duplicateStatus.isScanning) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    LinearProgressIndicator(
                                        progress = {
                                            if (duplicateStatus.totalCount > 0) duplicateStatus.scannedCount.toFloat() / duplicateStatus.totalCount else 0f
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { viewModel.scanForDuplicates() },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Find Duplicates")
                                        }
                                        if (duplicateStatus.duplicateGroups.isNotEmpty()) {
                                            OutlinedButton(
                                                onClick = { viewModel.clearDuplicates() },
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Clear Results")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (duplicateStatus.duplicateGroups.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Duplicate Groups",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.align(Alignment.Start)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            duplicateStatus.duplicateGroups.forEachIndexed { groupIndex, group ->
                                Text(
                                    text = "Group ${groupIndex + 1} (${group.size} items)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.Start).padding(vertical = 4.dp)
                                )
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(group, key = { it.id }) { item ->
                                        MediaGridThumbnail(
                                            media = item,
                                            onClick = {
                                                viewModel.setCurrentViewedMediaId(item.id)
                                                onMediaClick(item.id)
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(140.dp))
                    }
                } else if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No results found for \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val gridState = rememberLazyGridState()
                    val currentViewedId by viewModel.currentViewedMediaId.collectAsState()

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 8.dp,
                            bottom = 140.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = filteredItems,
                            key = { it.id },
                            contentType = { if (it.isVideo) "video_thumbnail" else "photo_thumbnail" }
                        ) { item ->
                            val onClick = remember(item.id) {
                                {
                                    viewModel.setCurrentViewedMediaId(item.id)
                                    onMediaClick(item.id)
                                }
                            }
                            MediaGridThumbnail(
                                media = item,
                                isTargetSharedItem = currentViewedId == item.id,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                onClick = onClick
                            )
                        }
                    }
                }
              }
            }
        }
    }
}

private data class SmartCategorySpec(
    val title: String,
    val icon: ImageVector,
    val lightBg: Color,
    val darkBg: Color,
    val lightText: Color,
    val darkText: Color
)

private val SmartCategorySpecs = listOf(
    SmartCategorySpec("Pets", Icons.Default.Pets, Color(0xFFFFF3E0), Color(0xFF3E2723), Color(0xFFE65100), Color(0xFFFFCC80)),
    SmartCategorySpec("Food", Icons.Default.Restaurant, Color(0xFFFBE9E7), Color(0xFF4E1A0C), Color(0xFFD84315), Color(0xFFFFAB91)),
    SmartCategorySpec("Documents", Icons.Default.Description, Color(0xFFE0F7FA), Color(0xFF00363A), Color(0xFF00838F), Color(0xFF80DEEA)),
    SmartCategorySpec("Nature", Icons.Default.Terrain, Color(0xFFE8F5E9), Color(0xFF1B3E20), Color(0xFF2E7D32), Color(0xFFA5D6A7)),
    SmartCategorySpec("Screenshots", Icons.Default.Smartphone, Color(0xFFF3E5F5), Color(0xFF311B92), Color(0xFF6A1B9A), Color(0xFFE1BEE7)),
    SmartCategorySpec("Selfies", Icons.Default.Face, Color(0xFFFCE4EC), Color(0xFF4A1228), Color(0xFFC2185B), Color(0xFFF8BBD0))
)
