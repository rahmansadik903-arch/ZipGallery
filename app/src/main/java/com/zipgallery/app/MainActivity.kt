package com.zipgallery.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zipgallery.app.data.model.GalleryImage
import com.zipgallery.app.data.model.UiToastEvent
import com.zipgallery.app.ui.i18n.LocalAppStrings
import com.zipgallery.app.ui.i18n.stringsFor
import com.zipgallery.app.ui.screens.GalleryScreen
import com.zipgallery.app.ui.theme.ZipGalleryTheme
import com.zipgallery.app.ui.viewmodel.ZipGalleryViewModel
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    private val viewModel: ZipGalleryViewModel by viewModels()

    private val pickMultipleZipsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importZips(uris)
        }
    }

    private val pickDownloadsTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        viewModel.onDownloadsFolderSelected(treeUri)
    }

    private val legacyWritePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = viewModel.consumePendingSaveImages()
        if (granted && pending != null) {
            viewModel.saveImagesToGallery(pending)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingZipIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = remember(state.language) { stringsFor(state.language) }
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(strings) {
                viewModel.events.collectLatest { event ->
                    val message = when (event) {
                        is UiToastEvent.ImportComplete -> strings.importCompleteSummary(
                            event.importedArchives,
                            event.totalImages,
                            event.emptyArchives,
                            event.failedArchives,
                        )
                        is UiToastEvent.SavedToGallery -> strings.savedSummary(
                            event.savedCount,
                            event.failedCount,
                        )
                        is UiToastEvent.DeletedImages -> strings.deletedImagesSummary(event.count)
                        is UiToastEvent.DeletedSection -> strings.deletedSectionSummary(event.name)
                        is UiToastEvent.Error -> event.detail
                        UiToastEvent.NoImagesToSave -> strings.noImagesToSave
                        UiToastEvent.NoImagesToShare -> strings.noImagesToShare
                    }
                    snackbarHostState.showSnackbar(message)
                }
            }

            CompositionLocalProvider(LocalAppStrings provides strings) {
                ZipGalleryTheme {
                    GalleryScreen(
                        state = state,
                        snackbarHostState = snackbarHostState,
                        onPickZips = ::launchZipPicker,
                        onOpenDownloadsScanner = { viewModel.openDownloadsSheet() },
                        onCloseDownloadsScanner = { viewModel.closeDownloadsSheet() },
                        onPickDownloadsFolder = {
                            pickDownloadsTreeLauncher.launch(viewModel.getDownloadsInitialUri())
                        },
                        onRescanDownloads = { viewModel.scanDownloads() },
                        onImportUris = { uris -> viewModel.importZips(uris) },
                        onCancelExtraction = { viewModel.cancelExtraction() },
                        onChangeSort = { order -> viewModel.setSectionSort(order) },
                        onChangeLanguage = { lang -> viewModel.setLanguage(lang) },
                        onToggleImageSelection = { id -> viewModel.toggleImageSelection(id) },
                        onToggleSectionSelection = { section -> viewModel.toggleSectionSelection(section) },
                        onSelectAll = { viewModel.selectAllImages() },
                        onClearSelection = { viewModel.clearSelection() },
                        onToggleSectionCollapsed = { id -> viewModel.toggleSectionCollapsed(id) },
                        onOpenViewer = { sectionId, imageId -> viewModel.openViewer(sectionId, imageId) },
                        onCloseViewer = { viewModel.closeViewer() },
                        onShareImages = { images -> shareImages(images, strings.shareChooserTitle) },
                        onSaveImages = { images -> saveImagesWithScopedStorage(images) },
                        onDeleteImages = { ids -> viewModel.deleteImages(ids) },
                        onDeleteSection = { sectionId -> viewModel.deleteSection(sectionId) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingZipIntent(intent)
    }

    private fun handleIncomingZipIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.importZips(listOf(uri))
        }
    }

    private fun launchZipPicker() {
        pickMultipleZipsLauncher.launch(
            arrayOf(
                "application/zip",
                "application/x-zip-compressed",
                "application/x-zip",
                "multipart/x-zip",
                "application/octet-stream",
            )
        )
    }

    private fun saveImagesWithScopedStorage(images: List<GalleryImage>) {
        // Android 10+ (API 29-36) needs zero permissions for MediaStore writes.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.saveImagesToGallery(images)
            return
        }

        // Android 7-9 (API 24-28): check WRITE_EXTERNAL_STORAGE cleanly.
        val hasPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            viewModel.saveImagesToGallery(images)
        } else {
            viewModel.setPendingSaveImages(images)
            legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun shareImages(images: List<GalleryImage>, chooserTitle: String) {
        val shareIntent = viewModel.createShareIntent(images, chooserTitle) ?: return
        runCatching { startActivity(shareIntent) }
    }
}
