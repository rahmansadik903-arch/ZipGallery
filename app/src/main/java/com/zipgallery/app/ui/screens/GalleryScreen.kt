package com.zipgallery.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zipgallery.app.data.model.AppLanguage
import com.zipgallery.app.data.model.GalleryImage
import com.zipgallery.app.data.model.GallerySection
import com.zipgallery.app.data.model.SectionSortOrder
import com.zipgallery.app.ui.components.DownloadsScannerSheet
import com.zipgallery.app.ui.components.EmptyGalleryView
import com.zipgallery.app.ui.components.ExtractionProgressDialog
import com.zipgallery.app.ui.components.ImageGridTile
import com.zipgallery.app.ui.components.SectionStickyHeader
import com.zipgallery.app.ui.i18n.LocalAppStrings
import com.zipgallery.app.ui.viewmodel.GalleryUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    state: GalleryUiState,
    snackbarHostState: SnackbarHostState,
    onPickZips: () -> Unit,
    onOpenDownloadsScanner: () -> Unit,
    onCloseDownloadsScanner: () -> Unit,
    onPickDownloadsFolder: () -> Unit,
    onRescanDownloads: () -> Unit,
    onImportUris: (List<Uri>) -> Unit,
    onCancelExtraction: () -> Unit,
    onChangeSort: (SectionSortOrder) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onToggleImageSelection: (Long) -> Unit,
    onToggleSectionSelection: (GallerySection) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleSectionCollapsed: (Long) -> Unit,
    onOpenViewer: (sectionId: Long, imageId: Long) -> Unit,
    onCloseViewer: () -> Unit,
    onShareImages: (List<GalleryImage>) -> Unit,
    onSaveImages: (List<GalleryImage>) -> Unit,
    onDeleteImages: (Collection<Long>) -> Unit,
    onDeleteSection: (Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val gridState = rememberLazyGridState()
    val expandFab by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset < 60
        }
    }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var langMenuExpanded by remember { mutableStateOf(false) }
    var pendingDeleteSection by remember { mutableStateOf<GallerySection?>(null) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }

    if (state.isSelectionMode && state.viewerTarget == null) {
        BackHandler(onBack = onClearSelection)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                AnimatedContent(
                    targetState = state.isSelectionMode,
                    label = "topBarMode",
                ) { selectionMode ->
                    if (selectionMode) {
                        SelectionTopBar(
                            selectedCount = state.selectedImageIds.size,
                            allSelected = state.selectedImageIds.size == state.totalImageCount && state.totalImageCount > 0,
                            onClear = onClearSelection,
                            onSelectAllToggle = {
                                if (state.selectedImageIds.size == state.totalImageCount) {
                                    onClearSelection()
                                } else {
                                    onSelectAll()
                                }
                            },
                            onShare = {
                                val selected = state.sections
                                    .flatMap { it.images }
                                    .filter { it.id in state.selectedImageIds }
                                onShareImages(selected)
                            },
                            onSave = {
                                val selected = state.sections
                                    .flatMap { it.images }
                                    .filter { it.id in state.selectedImageIds }
                                onSaveImages(selected)
                            },
                            onDelete = { confirmDeleteSelected = true },
                        )
                    } else {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            title = {
                                Column {
                                    Text(
                                        text = strings.appName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (state.sections.isNotEmpty()) {
                                        Text(
                                            text = strings.subtitleTemplate(
                                                state.sections.size,
                                                state.totalImageCount,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(onClick = onOpenDownloadsScanner) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = strings.scanDownloads,
                                    )
                                }

                                Box {
                                    IconButton(onClick = { sortMenuExpanded = true }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = strings.sortTitle,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = sortMenuExpanded,
                                        onDismissRequest = { sortMenuExpanded = false },
                                    ) {
                                        Text(
                                            text = strings.sortTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                        )
                                        HorizontalDivider()
                                        SortMenuItem(
                                            label = strings.sortDateNewest,
                                            selected = state.sortOrder == SectionSortOrder.IMPORT_DATE_DESC,
                                            onClick = {
                                                sortMenuExpanded = false
                                                onChangeSort(SectionSortOrder.IMPORT_DATE_DESC)
                                            },
                                        )
                                        SortMenuItem(
                                            label = strings.sortDateOldest,
                                            selected = state.sortOrder == SectionSortOrder.IMPORT_DATE_ASC,
                                            onClick = {
                                                sortMenuExpanded = false
                                                onChangeSort(SectionSortOrder.IMPORT_DATE_ASC)
                                            },
                                        )
                                        SortMenuItem(
                                            label = strings.sortNameAsc,
                                            selected = state.sortOrder == SectionSortOrder.NAME_ASC,
                                            onClick = {
                                                sortMenuExpanded = false
                                                onChangeSort(SectionSortOrder.NAME_ASC)
                                            },
                                        )
                                        SortMenuItem(
                                            label = strings.sortNameDesc,
                                            selected = state.sortOrder == SectionSortOrder.NAME_DESC,
                                            onClick = {
                                                sortMenuExpanded = false
                                                onChangeSort(SectionSortOrder.NAME_DESC)
                                            },
                                        )
                                    }
                                }

                                Box {
                                    IconButton(onClick = { langMenuExpanded = true }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Language,
                                            contentDescription = strings.languageSwitchLabel,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = langMenuExpanded,
                                        onDismissRequest = { langMenuExpanded = false },
                                    ) {
                                        SortMenuItem(
                                            label = strings.languageBengali,
                                            selected = state.language == AppLanguage.BENGALI,
                                            onClick = {
                                                langMenuExpanded = false
                                                onChangeLanguage(AppLanguage.BENGALI)
                                            },
                                        )
                                        SortMenuItem(
                                            label = strings.languageEnglish,
                                            selected = state.language == AppLanguage.ENGLISH,
                                            onClick = {
                                                langMenuExpanded = false
                                                onChangeLanguage(AppLanguage.ENGLISH)
                                            },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            },
            floatingActionButton = {
                if (state.sections.isNotEmpty() && !state.isSelectionMode) {
                    ExtendedFloatingActionButton(
                        onClick = onPickZips,
                        expanded = expandFab,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(strings.addZip) },
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            },
        ) { innerPadding ->
            if (!state.isLoaded) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.sections.isEmpty()) {
                EmptyGalleryView(
                    onAddZip = onPickZips,
                    onScanDownloads = onOpenDownloadsScanner,
                    modifier = Modifier.padding(innerPadding),
                )
            } else {
                // Strictly uniform 3-column grid: equal-size square cells, fixed 2dp spacing,
                // rows ordered left-to-right, top-to-bottom. No staggered or masonry layout.
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    state.sections.forEach { section ->
                        val sectionImageIds = section.images.map { it.id }
                        val selectedInSection = sectionImageIds.count { it in state.selectedImageIds }
                        val isAllSelected = sectionImageIds.isNotEmpty() &&
                            selectedInSection == sectionImageIds.size
                        val isSomeSelected = selectedInSection > 0 && !isAllSelected
                        val isCollapsed = section.id in state.collapsedSectionIds

                        stickyHeader(key = "header_${section.id}") {
                            SectionStickyHeader(
                                section = section,
                                isSelectionMode = state.isSelectionMode,
                                isAllSelected = isAllSelected,
                                isSomeSelected = isSomeSelected,
                                isCollapsed = isCollapsed,
                                onToggleCollapse = { onToggleSectionCollapsed(section.id) },
                                onLongPressSelectSection = { onToggleSectionSelection(section) },
                                onToggleSelectSection = { onToggleSectionSelection(section) },
                                onSaveSection = { onSaveImages(section.images) },
                                onShareSection = { onShareImages(section.images) },
                                onDeleteSection = { pendingDeleteSection = section },
                            )
                        }

                        if (!isCollapsed) {
                            items(
                                items = section.images,
                                key = { img -> "img_${img.id}" },
                                span = { GridItemSpan(1) },
                            ) { image ->
                                val isSelected = image.id in state.selectedImageIds
                                ImageGridTile(
                                    image = image,
                                    isSelected = isSelected,
                                    isSelectionMode = state.isSelectionMode,
                                    onClick = {
                                        if (state.isSelectionMode) {
                                            onToggleImageSelection(image.id)
                                        } else {
                                            onOpenViewer(section.id, image.id)
                                        }
                                    },
                                    onLongClick = { onToggleImageSelection(image.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen swipeable & zoomable viewer
        val viewerTarget = state.viewerTarget
        if (viewerTarget != null) {
            val viewerSection = state.sections.firstOrNull { it.id == viewerTarget.sectionId }
            if (viewerSection != null && viewerSection.images.isNotEmpty()) {
                FullScreenViewer(
                    section = viewerSection,
                    initialImageId = viewerTarget.initialImageId,
                    onClose = onCloseViewer,
                    onShare = { image -> onShareImages(listOf(image)) },
                    onSaveToGallery = { image -> onSaveImages(listOf(image)) },
                    onDelete = { image -> onDeleteImages(listOf(image.id)) },
                )
            }
        }
    }

    // Extraction progress dialog
    state.extractionProgress?.let { progress ->
        ExtractionProgressDialog(
            progress = progress,
            onCancel = onCancelExtraction,
        )
    }

    // Saving-to-gallery progress dialog
    if (state.isSavingToGallery) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = strings.savingProgress,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }

    // Downloads scanner sheet
    if (state.showDownloadsSheet) {
        DownloadsScannerSheet(
            hasSavedFolder = !state.downloadsTreeUri.isNullOrBlank(),
            isScanning = state.isScanningDownloads,
            files = state.scannedZipFiles,
            onPickFolder = onPickDownloadsFolder,
            onRescan = onRescanDownloads,
            onImportSelected = { selectedFiles ->
                onCloseDownloadsScanner()
                onImportUris(selectedFiles.map { Uri.parse(it.uriString) })
            },
            onDismiss = onCloseDownloadsScanner,
        )
    }

    // Delete section confirmation dialog
    pendingDeleteSection?.let { section ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSection = null },
            title = { Text(strings.deleteSectionConfirmTitle(section.displayName)) },
            text = { Text(strings.deleteSectionConfirmBody(section.imageCount)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSection = null
                        onDeleteSection(section.id)
                    },
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSection = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    // Delete selected images confirmation dialog
    if (confirmDeleteSelected) {
        val count = state.selectedImageIds.size
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text(strings.deleteImagesConfirmTitle(count)) },
            text = { Text(strings.deleteImagesConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteSelected = false
                        onDeleteImages(state.selectedImageIds)
                    },
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelected = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClear: () -> Unit,
    onSelectAllToggle: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalAppStrings.current
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        navigationIcon = {
            IconButton(onClick = onClear) {
                Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
            }
        },
        title = {
            Text(
                text = strings.selectedCount(selectedCount),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        actions = {
            IconButton(onClick = onSelectAllToggle) {
                Icon(
                    imageVector = Icons.Outlined.SelectAll,
                    contentDescription = if (allSelected) strings.deselectAll else strings.selectAll,
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Outlined.Share, contentDescription = strings.share)
            }
            IconButton(onClick = onSave) {
                Icon(Icons.Outlined.SaveAlt, contentDescription = strings.saveToGallery)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = strings.delete)
            }
        },
    )
}

@Composable
private fun SortMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        },
        trailingIcon = {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        onClick = onClick,
    )
}
