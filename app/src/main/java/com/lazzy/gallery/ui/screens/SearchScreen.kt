package com.lazzy.gallery.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lazzy.gallery.data.MediaModel
import java.time.LocalDate
import com.lazzy.gallery.ui.components.MediaGridThumbnail
import com.lazzy.gallery.ui.viewmodel.MediaViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    viewModel: MediaViewModel,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onMediaClick: (Long) -> Unit,
    onMemoryClick: (Long, String) -> Unit = { id, _ -> onMediaClick(id) }
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var isSearchActive by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    val filteredItems by viewModel.searchResults.collectAsState()
    val ocrStatus by viewModel.ocrStatus.collectAsState()
    val duplicateStatus by viewModel.duplicateStatus.collectAsState()
    val memories by viewModel.onThisDayMemories.collectAsState()
    val surpriseMemories by viewModel.surpriseMemories.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadOcrStatus()
        // Fresh random picks each time Search is opened.
        viewModel.loadMemories()
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) focusRequester.requestFocus()
    }

    LaunchedEffect(searchQuery, selectedCategory) {
        // Debounce text input; category taps apply immediately.
        if (searchQuery.isNotBlank()) kotlinx.coroutines.delay(250)
        viewModel.searchMedia(searchQuery, selectedCategory)
    }

    val isBrowsing = searchQuery.isBlank() && selectedCategory == "All"
    val headerBackground = MaterialTheme.colorScheme.primary
        .copy(alpha = 0.22f)
        .compositeOver(MaterialTheme.colorScheme.background)
    val searchCornerRadius by animateDpAsState(
        targetValue = if (isSearchActive) 20.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 320f),
        label = "SearchFieldShape"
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
            color = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { isSearchActive = it.isFocused },
                    placeholder = {
                        Text(
                            "Search photos, text and more",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty() || isSearchActive) {
                            IconButton(onClick = {
                                searchQuery = ""
                                isSearchActive = false
                                focusManager.clearFocus()
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(searchCornerRadius),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                val categories = listOf(
                    "All", "Pets", "Food", "Documents & Receipts",
                    "Nature", "Screenshots", "Has Text", "Videos"
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories) { category ->
                        val isSelected = selectedCategory == category
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategory = if (isSelected) "All" else category
                                focusManager.clearFocus()
                            },
                            label = {
                                Text(
                                    category,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = null
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isBrowsing) {
                    BrowseContent(
                        viewModel = viewModel,
                        memories = memories,
                        surpriseMemories = surpriseMemories,
                        ocrStatus = ocrStatus,
                        duplicateStatus = duplicateStatus,
                        onCategorySelected = { selectedCategory = it },
                        onMediaClick = onMediaClick,
                        onMemoryClick = onMemoryClick
                    )
                } else if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "No results found",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                if (searchQuery.isNotBlank()) "Nothing matches \"$searchQuery\"" else "No photos in this category",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val currentViewedId by viewModel.currentViewedMediaId.collectAsState()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 140.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = filteredItems,
                            key = { it.id },
                            contentType = { if (it.isVideo) "video_thumbnail" else "photo_thumbnail" }
                        ) { item ->
                            MediaGridThumbnail(
                                media = item,
                                isTargetSharedItem = currentViewedId == item.id,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                onClick = {
                                    viewModel.setCurrentViewedMediaId(item.id)
                                    onMediaClick(item.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseContent(
    viewModel: MediaViewModel,
    memories: List<MediaModel>,
    surpriseMemories: List<MediaModel>,
    ocrStatus: com.lazzy.gallery.ui.viewmodel.OcrStatus,
    duplicateStatus: com.lazzy.gallery.ui.viewmodel.DuplicateStatus,
    onCategorySelected: (String) -> Unit,
    onMediaClick: (Long) -> Unit,
    onMemoryClick: (Long, String) -> Unit
) {
    val todayLabel = remember {
        DateTimeFormatter.ofPattern("MMMM d")
            .format(LocalDate.now())
    }
    val memoryGroups = remember(memories) {
        memories
            .groupBy { Instant.ofEpochSecond(it.dateAdded).atZone(ZoneId.systemDefault()).year }
            .toList()
            .sortedByDescending { it.first }
    }
    val slides = remember(memoryGroups, surpriseMemories) {
        buildList {
            memoryGroups.forEach { (year, items) ->
                add(
                    MemorySlide(
                        coverUri = items.first().uri,
                        title = year.toString(),
                        subtitle = "${items.size} ${if (items.size == 1) "photo" else "photos"}",
                        ids = items.map { it.id },
                        source = "memory"
                    )
                )
            }
            surpriseMemories.take(12).forEach { item ->
                add(
                    MemorySlide(
                        coverUri = item.uri,
                        title = DateTimeFormatter.ofPattern("MMM d, yyyy")
                            .format(Instant.ofEpochSecond(item.dateAdded).atZone(ZoneId.systemDefault())),
                        subtitle = "Random pick",
                        ids = listOf(item.id),
                        source = "surprise"
                    )
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        if (slides.isNotEmpty()) {
            item {
                SectionHeader(
                    title = if (memoryGroups.isEmpty()) "Surprise me" else "Back on this date",
                    subtitle = if (memoryGroups.isEmpty()) "Random picks from your library" else todayLabel
                )
                Spacer(modifier = Modifier.height(12.dp))
                val carouselState = rememberCarouselState { slides.size }
                HorizontalMultiBrowseCarousel(
                    state = carouselState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp),
                    preferredItemWidth = 192.dp,
                    itemSpacing = 10.dp,
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) { index ->
                    val slide = slides[index]
                    MemoryCard(
                        slide = slide,
                        onClick = {
                            viewModel.setCurrentViewedMediaId(slide.ids.first())
                            onMemoryClick(slide.ids.first(), slide.source)
                        },
                        modifier = Modifier
                            .width(192.dp)
                            .height(204.dp)
                            .clip(MaterialTheme.shapes.extraLarge)
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Categories", subtitle = "Browse by what's in your photos")
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SmartCategorySpecs.chunked(2).forEach { rowSpecs ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowSpecs.forEach { spec ->
                            Surface(
                                onClick = { onCategorySelected(spec.category) },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(72.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = spec.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        spec.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Tools", subtitle = "Search inside photos and clean up copies")
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolRow(
                    icon = Icons.Outlined.TextFields,
                    title = "Text recognition",
                    subtitle = when {
                        ocrStatus.isScanning -> "Indexing ${ocrStatus.indexedCount} of ${ocrStatus.totalCount}"
                        ocrStatus.indexedCount > 0 -> "${ocrStatus.indexedCount} photos indexed"
                        else -> "Find text inside screenshots and documents"
                    },
                    progress = if (ocrStatus.isScanning && ocrStatus.totalCount > 0) {
                        ocrStatus.indexedCount.toFloat() / ocrStatus.totalCount
                    } else null,
                    actionLabel = if (ocrStatus.indexedCount > 0) "Re-index" else "Index",
                    secondaryActionLabel = if (ocrStatus.indexedCount > 0) "Clear" else null,
                    onAction = { viewModel.startOcrIndexing() },
                    onSecondaryAction = { viewModel.clearOcrIndexing() }
                )
                ToolRow(
                    icon = Icons.Default.CopyAll,
                    title = "Duplicate finder",
                    subtitle = when {
                        duplicateStatus.isScanning -> "Scanning ${duplicateStatus.scannedCount} of ${duplicateStatus.totalCount}"
                        duplicateStatus.duplicateGroups.isNotEmpty() -> {
                            val total = duplicateStatus.duplicateGroups.sumOf { it.size - 1 }
                            "$total duplicates in ${duplicateStatus.duplicateGroups.size} groups"
                        }
                        else -> "Find identical and similar photos"
                    },
                    progress = if (duplicateStatus.isScanning && duplicateStatus.totalCount > 0) {
                        duplicateStatus.scannedCount.toFloat() / duplicateStatus.totalCount
                    } else null,
                    actionLabel = "Find duplicates",
                    secondaryActionLabel = if (duplicateStatus.duplicateGroups.isNotEmpty()) "Clear" else null,
                    onAction = { viewModel.scanForDuplicates() },
                    onSecondaryAction = { viewModel.clearDuplicates() }
                )
            }
        }

        if (duplicateStatus.duplicateGroups.isNotEmpty()) {
            item {
                SectionHeader(title = "Duplicate groups")
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    duplicateStatus.duplicateGroups.forEachIndexed { index, group ->
                        Text(
                            "Group ${index + 1} · ${group.size} photos",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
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
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class MemorySlide(
    val coverUri: Uri,
    val title: String,
    val subtitle: String,
    val ids: List<Long>,
    val source: String
)

@Composable
private fun MemoryCard(
    slide: MemorySlide,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = slide.coverUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column {
                Text(
                    slide.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    slide.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun ToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    progress: Float?,
    actionLabel: String,
    secondaryActionLabel: String? = null,
    onAction: () -> Unit,
    onSecondaryAction: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (progress != null) {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onAction) {
                        Text(actionLabel)
                    }
                    if (secondaryActionLabel != null) {
                        TextButton(onClick = onSecondaryAction) {
                            Text(secondaryActionLabel)
                        }
                    }
                }
            }
        }
    }
}

private data class SmartCategorySpec(
    val title: String,
    val category: String,
    val icon: ImageVector
)

private val SmartCategorySpecs = listOf(
    SmartCategorySpec("Pets", "Pets", Icons.Default.Pets),
    SmartCategorySpec("Food", "Food", Icons.Default.Restaurant),
    SmartCategorySpec("Documents", "Documents & Receipts", Icons.Default.Description),
    SmartCategorySpec("Nature", "Nature", Icons.Default.Terrain),
    SmartCategorySpec("Screenshots", "Screenshots", Icons.Default.Smartphone),
    SmartCategorySpec("Selfies", "Selfies", Icons.Default.Face)
)
