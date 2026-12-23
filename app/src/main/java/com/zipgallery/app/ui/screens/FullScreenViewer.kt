package com.zipgallery.app.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.zipgallery.app.data.model.GalleryImage
import com.zipgallery.app.data.model.GallerySection
import com.zipgallery.app.ui.i18n.LocalAppStrings
import com.zipgallery.app.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullScreenViewer(
    section: GallerySection,
    initialImageId: Long,
    onClose: () -> Unit,
    onShare: (GalleryImage) -> Unit,
    onSaveToGallery: (GalleryImage) -> Unit,
    onDelete: (GalleryImage) -> Unit,
) {
    val strings = LocalAppStrings.current
    val images = section.images
    val initialIndex = remember(section.id, initialImageId) {
        images.indexOfFirst { it.id == initialImageId }.coerceAtLeast(0)
    }

    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { images.size },
    )

    var showChrome by remember { mutableStateOf(true) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var confirmDeleteImage by remember { mutableStateOf<GalleryImage?>(null) }
    var currentPageZoomed by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        currentPageZoomed = false
    }

    BackHandler(onBack = onClose)

    val safePage = pagerState.currentPage.coerceIn(0, (images.size - 1).coerceAtLeast(0))
    val currentImage = images.getOrNull(safePage)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !currentPageZoomed,
            key = { index -> images.getOrNull(index)?.id ?: index },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val image = images[page]
            ZoomableImagePage(
                image = image,
                isActivePage = page == pagerState.currentPage,
                onSingleTap = { showChrome = !showChrome },
                onZoomChanged = { zoomed ->
                    if (page == pagerState.currentPage) {
                        currentPageZoomed = zoomed
                    }
                },
            )
        }

        // Top overlay bar
        AnimatedVisibility(
            visible = showChrome && currentImage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.close,
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentImage?.fileName.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = section.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 10.dp),
                    ) {
                        Text(
                            text = "${Formatters.formatNumber(safePage + 1, strings.language)} / ${
                                Formatters.formatNumber(images.size, strings.language)
                            }",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Bottom overlay action bar
        AnimatedVisibility(
            visible = showChrome && currentImage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ViewerActionButton(
                            icon = Icons.Outlined.Share,
                            label = strings.share,
                            onClick = { currentImage?.let(onShare) },
                        )
                        ViewerActionButton(
                            icon = Icons.Outlined.SaveAlt,
                            label = strings.saveToGallery,
                            onClick = { currentImage?.let(onSaveToGallery) },
                        )
                        ViewerActionButton(
                            icon = Icons.Outlined.Info,
                            label = strings.imageInfo,
                            onClick = { showInfoDialog = true },
                        )
                        ViewerActionButton(
                            icon = Icons.Outlined.Delete,
                            label = strings.delete,
                            tint = Color(0xFFFFB4AB),
                            onClick = { confirmDeleteImage = currentImage },
                        )
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = strings.viewerHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }

    if (showInfoDialog && currentImage != null) {
        ImageInfoDialog(
            image = currentImage,
            sectionName = section.displayName,
            onDismiss = { showInfoDialog = false },
        )
    }

    confirmDeleteImage?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDeleteImage = null },
            title = { Text(strings.deleteImagesConfirmTitle(1)) },
            text = { Text(strings.deleteImagesConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteImage = null
                        onDelete(target)
                    },
                ) {
                    Text(strings.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteImage = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

@Composable
private fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 4.dp),
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint.copy(alpha = 0.92f),
            maxLines = 1,
        )
    }
}

@Composable
private fun ZoomableImagePage(
    image: GalleryImage,
    isActivePage: Boolean,
    onSingleTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var scale by remember(image.id) { mutableFloatStateOf(1f) }
    var offset by remember(image.id) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage && (scale != 1f || offset != Offset.Zero)) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    LaunchedEffect(scale) {
        onZoomChanged(scale > 1.02f)
    }

    fun clampOffset(candidate: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f || containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = ((targetScale - 1f) * containerSize.width) / 2f
        val maxY = ((targetScale - 1f) * containerSize.height) / 2f
        return Offset(
            x = candidate.x.coerceIn(-maxX, maxX),
            y = candidate.y.coerceIn(-maxY, maxY),
        )
    }

    val request = remember(image.absolutePath) {
        ImageRequest.Builder(context)
            .data(File(image.absolutePath))
            .size(Size.ORIGINAL)
            .crossfade(false)
            .build()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(image.id) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = { tapOffset ->
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val targetScale = 2.5f
                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                            val focalShift = (center - tapOffset) * (targetScale - 1f)
                            scale = targetScale
                            offset = clampOffset(focalShift, targetScale)
                        }
                    },
                )
            }
            .pointerInput(image.id) {
                // Custom gesture detector: only consumes 1-finger drags when zoomed in,
                // allowing HorizontalPager to swipe smoothly when scale == 1f.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (pointerCount >= 2) {
                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                            val newOffset = if (newScale > 1f) {
                                val adjust = if (centroid != Offset.Unspecified) {
                                    (centroid - center) * (1f - newScale / scale)
                                } else {
                                    Offset.Zero
                                }
                                clampOffset(offset + panChange + adjust, newScale)
                            } else {
                                Offset.Zero
                            }
                            scale = newScale
                            offset = newOffset
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (scale > 1.02f && pointerCount == 1) {
                            val newOffset = clampOffset(offset + panChange, scale)
                            if (abs(panChange.x) > 0.5f || abs(panChange.y) > 0.5f) {
                                offset = newOffset
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = request,
            contentDescription = image.fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

@Composable
private fun ImageInfoDialog(
    image: GalleryImage,
    sectionName: String,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var dimensions by remember(image.absolutePath) { mutableStateOf("—") }

    LaunchedEffect(image.absolutePath) {
        dimensions = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(image.absolutePath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    "${Formatters.formatNumber(opts.outWidth, strings.language)} × ${
                        Formatters.formatNumber(opts.outHeight, strings.language)
                    } px"
                } else {
                    "—"
                }
            }.getOrDefault("—")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.imageInfo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoRow(strings.infoFileName, image.fileName)
                InfoRow(strings.infoSection, sectionName)
                InfoRow(strings.infoPath, image.relativePath)
                InfoRow(strings.infoDimensions, dimensions)
                InfoRow(
                    strings.infoSize,
                    Formatters.formatFileSize(image.sizeBytes, strings.language),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
