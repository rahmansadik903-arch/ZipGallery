package com.zipgallery.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zipgallery.app.ZipGalleryApp
import com.zipgallery.app.data.model.AppLanguage
import com.zipgallery.app.data.model.ExtractionProgress
import com.zipgallery.app.data.model.GalleryImage
import com.zipgallery.app.data.model.GallerySection
import com.zipgallery.app.data.model.ScannedZipFile
import com.zipgallery.app.data.model.SectionSortOrder
import com.zipgallery.app.data.model.UiToastEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ViewerTarget(
    val sectionId: Long,
    val initialImageId: Long,
)

@Immutable
data class GalleryUiState(
    val sections: List<GallerySection> = emptyList(),
    val language: AppLanguage = AppLanguage.BENGALI,
    val sortOrder: SectionSortOrder = SectionSortOrder.IMPORT_DATE_DESC,
    val selectedImageIds: Set<Long> = emptySet(),
    val collapsedSectionIds: Set<Long> = emptySet(),
    val extractionProgress: ExtractionProgress? = null,
    val isSavingToGallery: Boolean = false,
    val viewerTarget: ViewerTarget? = null,
    val showDownloadsSheet: Boolean = false,
    val isScanningDownloads: Boolean = false,
    val downloadsTreeUri: String? = null,
    val scannedZipFiles: List<ScannedZipFile> = emptyList(),
    val isLoaded: Boolean = false,
) {
    val isSelectionMode: Boolean get() = selectedImageIds.isNotEmpty()
    val totalImageCount: Int get() = sections.sumOf { it.imageCount }
    val allImageIds: Set<Long>
        get() = sections.flatMap { s -> s.images.map { it.id } }.toSet()
}

class ZipGalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZipGalleryApp
    private val repository = app.repository
    private val preferences = app.preferences
    private val storageManager = app.storageManager

    private val selectedImageIds = MutableStateFlow<Set<Long>>(emptySet())
    private val collapsedSectionIds = MutableStateFlow<Set<Long>>(emptySet())
    private val extractionProgress = MutableStateFlow<ExtractionProgress?>(null)
    private val isSavingToGallery = MutableStateFlow(false)
    private val viewerTarget = MutableStateFlow<ViewerTarget?>(null)
    private val showDownloadsSheet = MutableStateFlow(false)
    private val isScanningDownloads = MutableStateFlow(false)
    private val scannedZipFiles = MutableStateFlow<List<ScannedZipFile>>(emptyList())

    private val _events = MutableSharedFlow<UiToastEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiToastEvent> = _events.asSharedFlow()

    private var importJob: Job? = null
    private var pendingSaveImages: List<GalleryImage>? = null

    private val sectionsFlow = repository.observeGallerySections(preferences.sectionSortFlow)

    private val coreDataFlow = combine(
        sectionsFlow,
        preferences.languageFlow,
        preferences.sectionSortFlow,
        preferences.downloadsTreeUriFlow,
    ) { sections, language, sortOrder, downloadsTreeUri ->
        CoreState(sections, language, sortOrder, downloadsTreeUri)
    }

    private val interactionFlow = combine(
        selectedImageIds,
        collapsedSectionIds,
        extractionProgress,
        isSavingToGallery,
        viewerTarget,
    ) { selected, collapsed, progress, saving, viewer ->
        InteractionState(selected, collapsed, progress, saving, viewer)
    }

    private val downloadsFlow = combine(
        showDownloadsSheet,
        isScanningDownloads,
        scannedZipFiles,
    ) { showSheet, scanning, scanned ->
        DownloadsState(showSheet, scanning, scanned)
    }

    val uiState: StateFlow<GalleryUiState> = combine(
        coreDataFlow,
        interactionFlow,
        downloadsFlow,
    ) { core, interaction, downloads ->
        val validImageIds = core.sections.flatMap { s -> s.images.map { it.id } }.toSet()
        val prunedSelection = interaction.selected.intersect(validImageIds)
        val validViewer = interaction.viewer?.takeIf { target ->
            core.sections.any { it.id == target.sectionId && it.images.isNotEmpty() }
        }
        GalleryUiState(
            sections = core.sections,
            language = core.language,
            sortOrder = core.sortOrder,
            selectedImageIds = prunedSelection,
            collapsedSectionIds = interaction.collapsed,
            extractionProgress = interaction.progress,
            isSavingToGallery = interaction.saving,
            viewerTarget = validViewer,
            showDownloadsSheet = downloads.showSheet,
            isScanningDownloads = downloads.scanning,
            downloadsTreeUri = core.downloadsTreeUri,
            scannedZipFiles = downloads.scanned,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GalleryUiState(),
    )

    init {
        viewModelScope.launch {
            repository.reconcileMissingFiles()
        }
    }

    fun getDownloadsInitialUri(): Uri? = storageManager.getDownloadsInitialUri()

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    fun setSectionSort(sortOrder: SectionSortOrder) {
        viewModelScope.launch { preferences.setSectionSort(sortOrder) }
    }

    fun importZips(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                val result = repository.importZipUris(uris) { progress ->
                    extractionProgress.value = progress
                }
                _events.emit(
                    UiToastEvent.ImportComplete(
                        importedArchives = result.importedArchives,
                        totalImages = result.totalImages,
                        emptyArchives = result.emptyArchives,
                        failedArchives = result.failedArchives,
                    )
                )
            } catch (_: CancellationException) {
                // User cancelled extraction cleanly
            } catch (e: Exception) {
                _events.emit(UiToastEvent.Error(e.localizedMessage ?: "Import error"))
            } finally {
                extractionProgress.value = null
            }
        }
    }

    fun cancelExtraction() {
        importJob?.cancel()
        importJob = null
        extractionProgress.value = null
    }

    fun openDownloadsSheet() {
        showDownloadsSheet.value = true
        scanDownloads()
    }

    fun closeDownloadsSheet() {
        showDownloadsSheet.value = false
    }

    fun onDownloadsFolderSelected(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                app.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            preferences.setDownloadsTreeUri(treeUri.toString())
            scanDownloads(treeUriOverride = treeUri)
        }
    }

    fun scanDownloads(treeUriOverride: Uri? = null) {
        viewModelScope.launch {
            isScanningDownloads.value = true
            try {
                val savedUri = treeUriOverride
                    ?: preferences.downloadsTreeUriFlow.first()?.let { Uri.parse(it) }
                scannedZipFiles.value = repository.scanDownloadsForZips(savedUri)
            } catch (e: Exception) {
                _events.emit(UiToastEvent.Error(e.localizedMessage ?: "Scan failed"))
            } finally {
                isScanningDownloads.value = false
            }
        }
    }

    fun toggleImageSelection(imageId: Long) {
        val current = selectedImageIds.value
        selectedImageIds.value = if (imageId in current) current - imageId else current + imageId
    }

    fun toggleSectionSelection(section: GallerySection) {
        val sectionIds = section.images.map { it.id }.toSet()
        if (sectionIds.isEmpty()) return
        val current = selectedImageIds.value
        selectedImageIds.value = if (sectionIds.all { it in current }) {
            current - sectionIds
        } else {
            current + sectionIds
        }
    }

    fun selectAllImages() {
        selectedImageIds.value = uiState.value.allImageIds
    }

    fun clearSelection() {
        selectedImageIds.value = emptySet()
    }

    fun toggleSectionCollapsed(sectionId: Long) {
        val current = collapsedSectionIds.value
        collapsedSectionIds.value = if (sectionId in current) {
            current - sectionId
        } else {
            current + sectionId
        }
    }

    fun openViewer(sectionId: Long, imageId: Long) {
        viewerTarget.value = ViewerTarget(sectionId = sectionId, initialImageId = imageId)
    }

    fun closeViewer() {
        viewerTarget.value = null
    }

    fun getSelectedImages(): List<GalleryImage> {
        val ids = selectedImageIds.value
        return uiState.value.sections
            .flatMap { it.images }
            .filter { it.id in ids }
    }

    fun deleteImages(imageIds: Collection<Long>) {
        if (imageIds.isEmpty()) return
        viewModelScope.launch {
            val count = repository.deleteImages(imageIds)
            selectedImageIds.value = selectedImageIds.value - imageIds.toSet()
            if (count > 0) {
                _events.emit(UiToastEvent.DeletedImages(count))
            }
        }
    }

    fun deleteSection(sectionId: Long) {
        viewModelScope.launch {
            val sectionName = repository.deleteSection(sectionId)
            if (sectionName != null) {
                collapsedSectionIds.value = collapsedSectionIds.value - sectionId
                _events.emit(UiToastEvent.DeletedSection(sectionName))
            }
        }
    }

    fun saveImagesToGallery(images: List<GalleryImage>) {
        if (images.isEmpty()) {
            viewModelScope.launch { _events.emit(UiToastEvent.NoImagesToSave) }
            return
        }
        viewModelScope.launch {
            isSavingToGallery.value = true
            try {
                val albumMap = uiState.value.sections.associate { it.id to it.displayName }
                val result = repository.saveImagesToGallery(images, albumMap)
                _events.emit(
                    UiToastEvent.SavedToGallery(
                        savedCount = result.savedCount,
                        failedCount = result.failedCount,
                    )
                )
            } finally {
                isSavingToGallery.value = false
            }
        }
    }

    fun setPendingSaveImages(images: List<GalleryImage>) {
        pendingSaveImages = images
    }

    fun consumePendingSaveImages(): List<GalleryImage>? {
        val copy = pendingSaveImages
        pendingSaveImages = null
        return copy
    }

    fun createShareIntent(images: List<GalleryImage>, chooserTitle: String): Intent? {
        val intent = storageManager.createShareIntent(images, chooserTitle)
        if (intent == null) {
            viewModelScope.launch { _events.emit(UiToastEvent.NoImagesToShare) }
        }
        return intent
    }

    private data class CoreState(
        val sections: List<GallerySection>,
        val language: AppLanguage,
        val sortOrder: SectionSortOrder,
        val downloadsTreeUri: String?,
    )

    private data class InteractionState(
        val selected: Set<Long>,
        val collapsed: Set<Long>,
        val progress: ExtractionProgress?,
        val saving: Boolean,
        val viewer: ViewerTarget?,
    )

    private data class DownloadsState(
        val showSheet: Boolean,
        val scanning: Boolean,
        val scanned: List<ScannedZipFile>,
    )
}
