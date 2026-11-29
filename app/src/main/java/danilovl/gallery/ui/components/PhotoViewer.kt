package danilovl.gallery.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import danilovl.gallery.data.Photo
import danilovl.gallery.data.thumbnailCacheKey
import danilovl.gallery.util.DateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f
private const val DISMISS_FRACTION = 0.18f
private const val MIN_DISMISS_SCALE = 0.6f
private const val FALLBACK_HEIGHT = 1600f

@Composable
fun PhotoViewer(
    photos: List<Photo>,
    initialIndex: Int,
    onPhotoChanged: (Photo) -> Unit,
    onDismiss: () -> Unit
) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(photos.indices)) { photos.size }
    var isZoomed by remember { mutableStateOf(false) }
    var dismissProgress by remember { mutableFloatStateOf(0f) }
    val isIdle by remember { derivedStateOf { dismissProgress == 0f } }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { android.util.Log.d("GalleryDbg", "viewer shown"); visible = true }
    val appear = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "appear",
        finishedListener = { if (it == 0f && !visible) onDismiss() }
    )

    val latestPhotos by rememberUpdatedState(photos)
    val latestOnPhotoChanged by rememberUpdatedState(onPhotoChanged)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            latestPhotos.getOrNull(page)?.let(latestOnPhotoChanged)
        }
    }

    Dialog(
        onDismissRequest = { visible = false },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val progress = dismissProgress
                    val alpha = (1f - progress * 5f).coerceIn(0f, 1f) * appear.value
                    val color = lerp(Color.Black, Color.White, (progress * 4f).coerceIn(0f, 1f))
                    drawRect(color.copy(alpha = alpha))
                },
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                pageSpacing = 16.dp,
                key = { photos[it].id },
                userScrollEnabled = isIdle && !isZoomed
            ) { page ->
                val isCurrent = page == pagerState.currentPage
                ZoomablePhotoPage(
                    photo = photos[page],
                    appear = { appear.value },
                    isCurrentPage = isCurrent,
                    onDismiss = { visible = false },
                    onDismissProgress = { if (isCurrent) dismissProgress = it },
                    onZoomedChanged = { if (isCurrent) isZoomed = it }
                )
            }

            val current = photos.getOrNull(pagerState.currentPage)
            if (current != null && !isZoomed) {
                PhotoInfoOverlay(
                    modifier = Modifier.align(Alignment.TopCenter),
                    photo = current,
                    alpha = { appear.value * (1f - dismissProgress * 5f).coerceIn(0f, 1f) }
                )
            }
        }
    }
}

@Composable
private fun PhotoInfoOverlay(
    modifier: Modifier = Modifier,
    photo: Photo,
    alpha: () -> Float
) {
    val text = remember(photo.id) { DateUtils.formatDateTime(photo.dateTaken) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .graphicsLayer { this.alpha = alpha() }
            .padding(top = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

/**
 * All gesture state lives in plain snapshot states that are read only inside
 * `graphicsLayer {}`, so dragging and zooming never trigger recomposition.
 */
@Composable
private fun ZoomablePhotoPage(
    photo: Photo,
    appear: () -> Float,
    isCurrentPage: Boolean,
    onDismiss: () -> Unit,
    onDismissProgress: (Float) -> Unit,
    onZoomedChanged: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    // pointerInput blocks outlive recompositions: always read the latest values.
    val isCurrent by rememberUpdatedState(isCurrentPage)
    val dismiss by rememberUpdatedState(onDismiss)
    val reportProgress by rememberUpdatedState(onDismissProgress)

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var imageSize by remember { mutableStateOf(Size.Zero) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    var animation by remember { mutableStateOf<Job?>(null) }

    fun dismissReference() = if (containerSize.height > 0f) containerSize.height else FALLBACK_HEIGHT
    fun progressOf(y: Float) = (abs(y) / dismissReference() / 2f).coerceIn(0f, 1f)

    fun setDrag(x: Float, y: Float) {
        dragX = x
        dragY = y
        if (isCurrent) reportProgress(progressOf(y))
    }

    fun clampOffsets(nextScale: Float) {
        val fit = fitScale(imageSize, containerSize)
        val maxX = maxOffset(imageSize.width, fit, nextScale, containerSize.width)
        val maxY = maxOffset(imageSize.height, fit, nextScale, containerSize.height)
        offsetX = offsetX.coerceIn(-maxX, maxX)
        offsetY = offsetY.coerceIn(-maxY, maxY)
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            animation?.cancel()
            scale = 1f
            offsetX = 0f
            offsetY = 0f
            dragX = 0f
            dragY = 0f
        }
    }

    val zoomed by remember { derivedStateOf { scale > 1f } }
    LaunchedEffect(zoomed, isCurrentPage) {
        if (isCurrentPage) onZoomedChanged(zoomed)
    }

    val context = LocalContext.current
    val request = remember(photo.id) {
        ImageRequest.Builder(context)
            .data(photo.uri)
            .placeholderMemoryCacheKey(thumbnailCacheKey(photo))
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it.toSize() }
            .pointerInput(photo.id) {
                detectTapGestures(
                    onDoubleTap = {
                        animation?.cancel()
                        val fromScale = scale
                        val fromX = offsetX
                        val fromY = offsetY
                        val toScale = if (scale > 1f) 1f else DOUBLE_TAP_SCALE
                        animation = scope.launch {
                            animate(0f, 1f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { f, _ ->
                                scale = lerp(fromScale, toScale, f)
                                offsetX = lerp(fromX, 0f, f)
                                offsetY = lerp(fromY, 0f, f)
                            }
                        }
                    }
                )
            }
            .pointerInput(photo.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    animation?.cancel()
                    var isDraggingDown = false
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        val pan = event.calculatePan()

                        if (pressed >= 2) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, MAX_SCALE)
                            offsetX += pan.x
                            offsetY += pan.y
                            clampOffsets(scale)
                            event.changes.forEach { it.consume() }
                        } else if (pressed == 1) {
                            if (scale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                                clampOffsets(scale)
                                event.changes.forEach { it.consume() }
                            } else if (isCurrent && (isDraggingDown || abs(pan.y) > abs(pan.x))) {
                                isDraggingDown = true
                                setDrag(dragX + pan.x, dragY + pan.y)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (scale <= 1f && isCurrent && isDraggingDown) {
                        if (abs(dragY) > dismissReference() * DISMISS_FRACTION) {
                            dismiss()
                        } else {
                            val fromX = dragX
                            val fromY = dragY
                            animation = scope.launch {
                                animate(
                                    1f, 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { f, _ -> setDrag(fromX * f, fromY * f) }
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onState = { state ->
                if (state is AsyncImagePainter.State.Success) {
                    imageSize = state.painter.intrinsicSize
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dismissScale = 1f - progressOf(dragY) * (1f - MIN_DISMISS_SCALE)
                    alpha = appear()
                    scaleX = scale * dismissScale
                    scaleY = scale * dismissScale
                    translationX = offsetX + dragX
                    translationY = offsetY + dragY
                }
        )
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

private fun fitScale(image: Size, container: Size): Float =
    if (image.width > 0f && image.height > 0f) {
        min(container.width / image.width, container.height / image.height)
    } else {
        1f
    }

private fun maxOffset(imageDimension: Float, fit: Float, scale: Float, containerDimension: Float): Float =
    max(0f, (imageDimension * fit * scale - containerDimension) / 2f)
