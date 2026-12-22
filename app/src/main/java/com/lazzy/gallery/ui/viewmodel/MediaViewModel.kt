package com.lazzy.gallery.ui.viewmodel

import android.app.PendingIntent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.lazzy.gallery.data.Album
import com.lazzy.gallery.data.AlbumInfo
import com.lazzy.gallery.data.ExifMetadata
import com.lazzy.gallery.data.FilterType
import com.lazzy.gallery.data.MediaModel
import com.lazzy.gallery.data.MediaRepository
import com.lazzy.gallery.data.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Immutable
data class OcrStatus(
    val indexedCount: Int = 0,
    val totalCount: Int = 0,
    val isScanning: Boolean = false
)

@Immutable
data class DuplicateStatus(
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val isScanning: Boolean = false,
    val duplicateGroups: List<List<MediaModel>> = emptyList()
)

class MediaViewModel(private val repository: MediaRepository) : ViewModel() {

    private val mediaLoadMutex = Mutex()
    @Volatile
    private var lastResumeSyncMs: Long = 0L

    // No full-library in-memory list is kept; screens use paged/scoped queries.
    private val _isInitialLoadComplete = MutableStateFlow(false)
    val isInitialLoadComplete: StateFlow<Boolean> = _isInitialLoadComplete

    // Items selected for batch actions.
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode

    // Current library sort and filter.
    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder: StateFlow<SortOrder> = _sortOrder

    private val _filterType = MutableStateFlow(FilterType.ALL)
    val filterType: StateFlow<FilterType> = _filterType

    private val _albums = MutableStateFlow<List<Album>>(emptyList())
    val albums: StateFlow<List<Album>> = _albums

    private val _albumMediaItems = MutableStateFlow<List<MediaModel>>(emptyList())
    val albumMediaItems: StateFlow<List<MediaModel>> = _albumMediaItems

    private val _trashedItems = MutableStateFlow<List<MediaModel>>(emptyList())
    val trashedItems: StateFlow<List<MediaModel>> = _trashedItems

    private val _favoriteMediaItems = MutableStateFlow<List<MediaModel>>(emptyList())
    val favoriteMediaItems: StateFlow<List<MediaModel>> = _favoriteMediaItems

    private val _currentViewedMediaId = MutableStateFlow<Long?>(null)
    val currentViewedMediaId: StateFlow<Long?> = _currentViewedMediaId

    private val _currentViewedIndex = MutableStateFlow(-1)
    val currentViewedIndex: StateFlow<Int> = _currentViewedIndex

    private val _libraryColumns = MutableStateFlow(repository.getLibraryColumns())
    val libraryColumns: StateFlow<Int> = _libraryColumns

    private val _albumColumns = MutableStateFlow(repository.getAlbumColumns())
    val albumColumns: StateFlow<Int> = _albumColumns

    private val _isDarkMode = MutableStateFlow(repository.isDarkMode())
    val isDarkMode: StateFlow<Boolean> = _isDarkMode

    private val _useDynamicColor = MutableStateFlow(repository.isDynamicColor())
    val useDynamicColor: StateFlow<Boolean> = _useDynamicColor

    private val _accentColorIndex = MutableStateFlow(repository.getAccentColorIndex())
    val accentColorIndex: StateFlow<Int> = _accentColorIndex

    private val _autoPlayVideo = MutableStateFlow(repository.getAutoPlayVideo())
    val autoPlayVideo: StateFlow<Boolean> = _autoPlayVideo

    private val _loopVideo = MutableStateFlow(repository.getLoopVideo())
    val loopVideo: StateFlow<Boolean> = _loopVideo

    private val _animateGifsThumbnail = MutableStateFlow(repository.getAnimateGifsThumbnail())
    val animateGifsThumbnail: StateFlow<Boolean> = _animateGifsThumbnail

    private val _dateTimeFormat = MutableStateFlow(repository.getDateTimeFormat())
    val dateTimeFormat: StateFlow<String> = _dateTimeFormat

    private val _showHiddenItems = MutableStateFlow(repository.getShowHiddenItems())
    val showHiddenItems: StateFlow<Boolean> = _showHiddenItems

    private val _defaultStartScreen = MutableStateFlow(repository.getDefaultStartScreen())
    val defaultStartScreen: StateFlow<String> = _defaultStartScreen

    private val _rightButtonAction = MutableStateFlow(repository.getRightButtonAction())
    val rightButtonAction: StateFlow<String> = _rightButtonAction

    fun setRightButtonAction(action: String) {
        repository.setRightButtonAction(action)
        _rightButtonAction.value = action
    }

    fun setLibraryColumns(columns: Int) {
        repository.setLibraryColumns(columns)
        _libraryColumns.value = columns
    }

    fun setAlbumColumns(columns: Int) {
        repository.setAlbumColumns(columns)
        _albumColumns.value = columns
    }

    fun setDarkMode(enabled: Boolean) {
        repository.setDarkMode(enabled)
        _isDarkMode.value = enabled
    }

    fun setDynamicColor(enabled: Boolean) {
        repository.setDynamicColor(enabled)
        _useDynamicColor.value = enabled
    }

    fun setAccentColorIndex(index: Int) {
        repository.setAccentColorIndex(index)
        _accentColorIndex.value = index
    }

    fun setAutoPlayVideo(enabled: Boolean) {
        repository.setAutoPlayVideo(enabled)
        _autoPlayVideo.value = enabled
    }

    fun setLoopVideo(enabled: Boolean) {
        repository.setLoopVideo(enabled)
        _loopVideo.value = enabled
    }

    fun setAnimateGifsThumbnail(enabled: Boolean) {
        repository.setAnimateGifsThumbnail(enabled)
        _animateGifsThumbnail.value = enabled
    }

    fun setDateTimeFormat(format: String) {
        repository.setDateTimeFormat(format)
        _dateTimeFormat.value = format
    }

    fun setShowHiddenItems(enabled: Boolean) {
        repository.setShowHiddenItems(enabled)
        _showHiddenItems.value = enabled
        loadMedia()
    }

    fun setDefaultStartScreen(route: String) {
        repository.setDefaultStartScreen(route)
        _defaultStartScreen.value = route
    }

    private val _ocrStatus = MutableStateFlow(OcrStatus())
    val ocrStatus: StateFlow<OcrStatus> = _ocrStatus

    fun loadOcrStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repository.getOcrIndexedCount()
            _ocrStatus.value = _ocrStatus.value.copy(indexedCount = count)
        }
    }

    fun startOcrIndexing() {
        if (_ocrStatus.value.isScanning) return
        viewModelScope.launch(Dispatchers.IO) {
            _ocrStatus.value = _ocrStatus.value.copy(isScanning = true)
            repository.runOcrIndexing { indexed, total ->
                _ocrStatus.value = OcrStatus(indexedCount = indexed, totalCount = total, isScanning = true)
            }
            _ocrStatus.value = _ocrStatus.value.copy(isScanning = false)
            loadMedia()
        }
    }

    fun clearOcrIndexing() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearOcrData()
            loadOcrStatus()
            loadMedia()
        }
    }

    fun extractTextForMedia(mediaModel: MediaModel, onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = repository.extractTextFromMedia(mediaModel.id, mediaModel.uri)
            withContext(Dispatchers.Main) {
                onResult(text)
            }
        }
    }

    private val _duplicateStatus = MutableStateFlow(DuplicateStatus())
    val duplicateStatus: StateFlow<DuplicateStatus> = _duplicateStatus

    fun scanForDuplicates() {
        if (_duplicateStatus.value.isScanning) return
        viewModelScope.launch(Dispatchers.IO) {
            _duplicateStatus.value = DuplicateStatus(isScanning = true)
            val groups = repository.findDuplicateMedia { scanned, total ->
                _duplicateStatus.value = DuplicateStatus(scannedCount = scanned, totalCount = total, isScanning = true)
            }
            _duplicateStatus.value = DuplicateStatus(isScanning = false, duplicateGroups = groups)
        }
    }

    fun clearDuplicates() {
        _duplicateStatus.value = DuplicateStatus()
    }

    val persons: StateFlow<List<com.lazzy.gallery.data.local.PersonEntity>> = repository.observePersonsFlow()
        .flowOn(Dispatchers.Default)
        .conflate()
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    private val _personMediaItems = MutableStateFlow<List<MediaModel>>(emptyList())
    val personMediaItems: StateFlow<List<MediaModel>> = _personMediaItems

    fun renamePerson(personId: Long, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.renamePerson(personId, newName)
        }
    }

    fun loadPersonMedia(personId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val items = repository.fetchMediaByPerson(personId)
            _personMediaItems.value = items
        }
    }

    private val _isScanningFaces = MutableStateFlow(false)
    val isScanningFaces: StateFlow<Boolean> = _isScanningFaces

    fun scanFaces(force: Boolean = false) {
        if (_isScanningFaces.value) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!force && !repository.hasPendingFaceScans()) return@launch

            // Let initial UI/frame rendering settle before expensive ML work.
            kotlinx.coroutines.delay(2_000)
            _isScanningFaces.value = true
            repository.scanFacesForMedia(30)
            _isScanningFaces.value = false
        }
    }

    fun setCurrentViewedMedia(id: Long?, index: Int = -1) {
        _currentViewedMediaId.value = id
        _currentViewedIndex.value = index
    }

    fun setCurrentViewedMediaId(id: Long?) {
        setCurrentViewedMedia(id, -1)
    }

    // Scoped detail/search data (avoid keeping/observing the full library in memory).
    private val _detailMediaItems = MutableStateFlow<List<MediaModel>>(emptyList())
    val detailMediaItems: StateFlow<List<MediaModel>> = _detailMediaItems

    private val _searchResults = MutableStateFlow<List<MediaModel>>(emptyList())
    val searchResults: StateFlow<List<MediaModel>> = _searchResults

    private val _errorEvent = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 1)
    val errorEvent: kotlinx.coroutines.flow.SharedFlow<String> = _errorEvent

    private var lastDetailSource = ""
    private var lastDetailAlbumName = ""
    private var lastAlbumName = ""

    fun loadDetailMedia(source: String = "", albumName: String = "") {
        lastDetailSource = source
        lastDetailAlbumName = albumName
        viewModelScope.launch(Dispatchers.IO) {
            val decodedAlbum = if (albumName.isNotBlank()) {
                try { java.net.URLDecoder.decode(albumName, "UTF-8") } catch (_: Exception) { albumName }
            } else ""
            val items = when (source) {
                "album" -> if (decodedAlbum.isNotBlank()) repository.fetchMediaByAlbum(decodedAlbum) else repository.searchMedia("", FilterType.ALL, 1500)
                "favorites" -> repository.searchMedia("", FilterType.FAVORITES, 2000)
                "bin" -> repository.fetchAllMedia(includeTrashed = true).filter { it.isTrashed }
                "person" -> _personMediaItems.value
                else -> repository.searchMedia("", FilterType.ALL, 1500)
            }
            _detailMediaItems.value = items
        }
    }

    fun searchMedia(query: String, category: String = "All") {
        viewModelScope.launch(Dispatchers.IO) {
            val q = query.trim()
            // Use DB for text + coarse type filters; apply remaining category rules in-memory on bounded result.
            val baseFilter = when (category) {
                "Videos" -> FilterType.VIDEOS_ONLY
                "Favorites" -> FilterType.FAVORITES
                "Screenshots" -> FilterType.SCREENSHOTS
                else -> FilterType.ALL
            }
            val base = repository.searchMedia(q, baseFilter, limit = if (q.isBlank() && category == "All") 120 else 400)
            val filtered = if (category in listOf("All", "Videos", "Favorites", "Screenshots")) {
                base
            } else {
                base.filter { item ->
                    when (category) {
                        "Documents & Receipts", "Documents" -> {
                            val text = ((item.ocrText ?: "") + " " + item.displayName + " " + item.albumName).lowercase()
                            text.contains("receipt") || text.contains("invoice") || text.contains("total") ||
                                text.contains("document") || text.contains("id") || text.contains("card") || text.contains("bill")
                        }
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
                        else -> com.lazzy.gallery.data.FaceDetectionHelper.categorizeMedia(item) == category
                    }
                }
            }
            _searchResults.value = filtered
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val pagedMediaItems: Flow<PagingData<MediaModel>> = _sortOrder
        .flatMapLatest { sort -> repository.getPagedMediaFlow(sort) }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            // Observe SQL-grouped albums immediately from Room.
            launch {
                repository.observeAlbumsFlow().collect { albumList ->
                    if (_albums.value != albumList) {
                        _albums.value = albumList
                    }
                }
            }

            _isInitialLoadComplete.value = true

            // Sync with MediaStore in background after startup settles so first scroll stays smooth.
            launch {
                kotlinx.coroutines.delay(20_000)
                try {
                    repository.syncMediaStoreWithRoom()
                } catch (_: Exception) { }
            }

            // Listen for external MediaStore changes.
            launch {
                kotlinx.coroutines.delay(25_000)
                repository.observeMediaStoreChanges().collect {
                    repository.syncMediaStoreWithRoom()
                }
            }
        }
    }

    fun forceRefreshMediaStore() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.syncMediaStoreWithRoom(force = true)
            _isInitialLoadComplete.value = true
        }
    }

    fun loadMedia(publishLoadedState: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            mediaLoadMutex.withLock {
                _isInitialLoadComplete.value = true
            }
        }
    }

    /** Rechecks MediaStore when the activity returns to the foreground. */
    fun refreshOnResume() {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (now - lastResumeSyncMs < 30_000L) return@launch
            lastResumeSyncMs = now
            repository.syncMediaStoreWithRoom()
        }
    }

    /** Immediately syncs Room and all screen state after a trash/restore/delete completes. */
    fun refreshAfterMediaChange() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.retryPendingOperations()
            repository.syncMediaStoreWithRoom(force = true)
            loadTrashedMedia()
            loadFavoriteMedia()
            if (lastAlbumName.isNotBlank()) loadAlbumMedia(lastAlbumName)
            loadDetailMedia(lastDetailSource, lastDetailAlbumName)
            _isInitialLoadComplete.value = true
        }
    }

    private fun runMediaAction(action: () -> PendingIntent?): PendingIntent? {
        val intent = try {
            action()
        } catch (e: Exception) {
            _errorEvent.tryEmit(e.message ?: "Could not update media")
            return null
        }
        // No consent prompt means the change already happened; refresh immediately.
        if (intent == null) refreshAfterMediaChange()
        return intent
    }

    fun togglePinAlbum(albumName: String) {
        repository.togglePinAlbum(albumName)
    }

    fun toggleHideAlbum(albumName: String) {
        repository.toggleHideAlbum(albumName)
        // Albums flow/paging reflect hidden albums on next refresh/sync.
    }

    suspend fun getAlbumInfo(albumName: String): AlbumInfo {
        return repository.fetchAlbumInfo(albumName)
    }

    suspend fun deleteAlbum(albumName: String): PendingIntent? {
        val items = repository.fetchMediaByAlbum(albumName)
        val uris = items.map { it.uri }
        if (uris.isEmpty()) return null
        return runMediaAction { repository.createTrashIntent(uris, true) }
    }

    fun loadAlbumMedia(albumName: String) {
        lastAlbumName = albumName
        viewModelScope.launch(Dispatchers.IO) {
            val loaded = repository.fetchMediaByAlbum(albumName)
            _albumMediaItems.value = loaded
        }
    }

    fun loadTrashedMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            _trashedItems.value = repository.fetchAllMedia(includeTrashed = true).filter { it.isTrashed }
        }
    }

    fun loadFavoriteMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            _favoriteMediaItems.value = repository.fetchFavoriteMedia()
        }
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    fun setFilterType(type: FilterType) {
        _filterType.value = type
    }

    fun setSelectedIds(ids: Set<Long>) {
        _selectedIds.value = ids
        _isSelectionMode.value = ids.isNotEmpty()
    }

    fun toggleSelection(id: Long) {
        val current = _selectedIds.value.toMutableSet()
        if (current.contains(id)) {
            current.remove(id)
        } else {
            current.add(id)
        }
        _selectedIds.value = current
        _isSelectionMode.value = current.isNotEmpty()
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
        _isSelectionMode.value = false
    }

    fun selectAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val allIds = repository.getAllActiveIds().toSet()
            _selectedIds.value = allIds
            _isSelectionMode.value = allIds.isNotEmpty()
        }
    }

    fun trashMedia(uris: List<Uri>): PendingIntent? {
        return runMediaAction { repository.createTrashIntent(uris, true) }
    }

    fun restoreMedia(uris: List<Uri>): PendingIntent? {
        return runMediaAction { repository.createTrashIntent(uris, false) }
    }

    fun deleteMediaPermanently(uris: List<Uri>): PendingIntent? {
        return runMediaAction { repository.createDeleteIntent(uris) }
    }

    suspend fun trashSelectedMedia(): PendingIntent? {
        val ids = _selectedIds.value.toList()
        clearSelection()
        if (ids.isEmpty()) return null
        val uris = repository.getUrisByIds(ids)
        return trashMedia(uris)
    }

    fun shareSelectedMedia() {
        val ids = _selectedIds.value.toList()
        clearSelection()
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val uris = repository.getUrisByIds(ids)
            if (uris.isNotEmpty()) {
                repository.shareMedia(uris)
            }
        }
    }

    fun shareSingleMedia(media: MediaModel) {
        repository.shareMedia(listOf(media.uri), media.mimeType)
    }

    fun toggleHideMedia(mediaId: Long) {
        repository.toggleHideMedia(mediaId)
        loadMedia()
    }

    fun toggleFavorite(mediaId: Long): Boolean {
        val isFav = repository.toggleFavorite(mediaId)
        loadMedia()
        loadFavoriteMedia()
        return isFav
    }

    suspend fun getExifInfo(media: MediaModel): ExifMetadata = repository.getExifInfo(media)

    fun renameMedia(media: MediaModel, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.renameMedia(media, newName)
            loadMedia()
        }
    }

    fun copyToClipboard(media: MediaModel) {
        repository.copyToClipboard(media)
    }

    fun openWith(media: MediaModel) {
        repository.openWith(media.uri, media.mimeType)
    }

    fun setWallpaper(media: MediaModel) {
        repository.setWallpaper(media.uri)
    }

    fun printImage(media: MediaModel) {
        repository.printImage(media)
    }

    fun showOnMap(media: MediaModel) {
        repository.showOnMap(media)
    }

    fun createNewAlbum(albumName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.createNewAlbum(albumName)
            loadMedia()
        }
    }

    fun copyMediaToAlbum(media: MediaModel, targetAlbumName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.copyMediaToAlbum(media, targetAlbumName)
            loadMedia()
        }
    }
}
