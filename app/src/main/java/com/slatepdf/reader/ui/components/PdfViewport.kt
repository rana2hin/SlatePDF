package com.slatepdf.reader.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.slatepdf.reader.engine.PdfDocumentEngine
import com.slatepdf.reader.model.InkStroke
import com.slatepdf.reader.model.InkTool
import com.slatepdf.reader.model.PageViewMode
import com.slatepdf.reader.model.PdfTab
import com.slatepdf.reader.model.ReadingTheme
import com.slatepdf.reader.model.buildPageSpreads
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun PdfViewport(
    tab: PdfTab,
    pdfEngine: PdfDocumentEngine,
    listState: LazyListState,
    onVisiblePageChanged: (Int) -> Unit,
    onTapPage: () -> Unit,
    onDoubleTapZoom: (Float) -> Unit,
    onAddStroke: (pageIndex: Int, stroke: InkStroke) -> Unit,
    modifier: Modifier = Modifier
) {
    val spreads = remember(tab.pageCount, tab.coverPageSeparate) {
        buildPageSpreads(tab.pageCount, tab.coverPageSeparate)
    }

    val colorFilter = remember(tab.readingTheme) {
        readingThemeColorFilter(tab.readingTheme)
    }

    val canvasBackground = when (tab.readingTheme) {
        ReadingTheme.DAY -> MaterialTheme.colorScheme.surfaceContainerLowest
        ReadingTheme.SEPIA -> Color(0xFFEDE2CE)
        ReadingTheme.DARK_INVERT -> Color(0xFF14161A)
        ReadingTheme.OLED_BLACK -> Color(0xFF000000)
    }

    // Track first visible page/spread
    LaunchedEffect(listState, tab.viewMode, spreads) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { itemIdx ->
                val pageIdx = if (tab.viewMode == PageViewMode.DUAL_SPREAD) {
                    spreads.getOrNull(itemIdx)?.leftPageIndex ?: 0
                } else {
                    itemIdx
                }
                onVisiblePageChanged(pageIdx)
            }
    }

    var panOffset by remember(tab.id, tab.zoomScale) { mutableStateOf(Offset.Zero) }
    if (tab.zoomScale <= 1.01f && panOffset != Offset.Zero) {
        panOffset = Offset.Zero
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBackground)
            .pointerInput(tab.id, tab.zoomScale, tab.inkTool) {
                if (tab.inkTool == InkTool.NONE) {
                    detectTapGestures(
                        onTap = { onTapPage() },
                        onDoubleTap = {
                            val nextZoom = if (tab.zoomScale > 1.25f) 1f else 2f
                            onDoubleTapZoom(nextZoom)
                        }
                    )
                }
            }
    ) {
        val density = LocalDensity.current
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val isDual = tab.viewMode == PageViewMode.DUAL_SPREAD
        val singleRenderWidthPx = ((viewportWidthPx - with(density) { 32.dp.toPx() }) * tab.zoomScale)
            .toInt()
            .coerceIn(320, 2600)
        val dualRenderWidthPx = (((viewportWidthPx - with(density) { 44.dp.toPx() }) / 2f) * tab.zoomScale)
            .toInt()
            .coerceIn(280, 1800)

        LazyColumn(
            state = listState,
            userScrollEnabled = tab.inkTool == InkTool.NONE,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = tab.zoomScale
                    scaleY = tab.zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
        ) {
            if (!isDual) {
                items(
                    count = tab.pageCount,
                    key = { pageIndex -> "${tab.id}_single_$pageIndex" }
                ) { pageIndex ->
                    PdfPageCard(
                        tab = tab,
                        pageIndex = pageIndex,
                        pdfEngine = pdfEngine,
                        targetWidthPx = singleRenderWidthPx,
                        colorFilter = colorFilter,
                        onAddStroke = { stroke -> onAddStroke(pageIndex, stroke) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                items(
                    count = spreads.size,
                    key = { idx -> "${tab.id}_spread_${spreads[idx].leftPageIndex}_${spreads[idx].rightPageIndex}" }
                ) { idx ->
                    val spread = spreads[idx]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PdfPageCard(
                            tab = tab,
                            pageIndex = spread.leftPageIndex,
                            pdfEngine = pdfEngine,
                            targetWidthPx = dualRenderWidthPx,
                            colorFilter = colorFilter,
                            onAddStroke = { stroke -> onAddStroke(spread.leftPageIndex, stroke) },
                            modifier = Modifier.weight(1f)
                        )
                        if (spread.rightPageIndex != null) {
                            PdfPageCard(
                                tab = tab,
                                pageIndex = spread.rightPageIndex,
                                pdfEngine = pdfEngine,
                                targetWidthPx = dualRenderWidthPx,
                                colorFilter = colorFilter,
                                onAddStroke = { stroke -> onAddStroke(spread.rightPageIndex, stroke) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            // Keep solo cover / trailing last page centered & proportional
                            Box(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    tab: PdfTab,
    pageIndex: Int,
    pdfEngine: PdfDocumentEngine,
    targetWidthPx: Int,
    colorFilter: ColorFilter?,
    onAddStroke: (InkStroke) -> Unit,
    modifier: Modifier = Modifier
) {
    val aspectRatio by produceState(initialValue = 0.707f, tab.uri, pageIndex) {
        value = pdfEngine.getPageAspectRatio(tab.uri, pageIndex)
    }

    val bitmap by produceState<Bitmap?>(initialValue = null, tab.uri, pageIndex, targetWidthPx) {
        value = pdfEngine.renderPage(tab.uri, pageIndex, targetWidthPx, isThumbnail = false)
    }

    val committedStrokes = tab.strokesByPage[pageIndex].orEmpty()
    val activeStrokePoints = remember(tab.id, pageIndex) { mutableStateListOf<Offset>() }

    Box(
        modifier = modifier
            .aspectRatio(aspectRatio.coerceIn(0.45f, 2.2f))
            .shadow(4.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }

        // Ink & Highlighter Annotation Overlay
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tab.inkTool, tab.inkColor, tab.highlighterColor, pageIndex) {
                    if (tab.inkTool == InkTool.NONE) return@pointerInput
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            activeStrokePoints.clear()
                            activeStrokePoints.add(
                                Offset(
                                    (startOffset.x / size.width).coerceIn(0f, 1f),
                                    (startOffset.y / size.height).coerceIn(0f, 1f)
                                )
                            )
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = change.position
                            activeStrokePoints.add(
                                Offset(
                                    (pos.x / size.width).coerceIn(0f, 1f),
                                    (pos.y / size.height).coerceIn(0f, 1f)
                                )
                            )
                        },
                        onDragEnd = {
                            if (activeStrokePoints.size >= 2) {
                                val isHighlighter = tab.inkTool == InkTool.HIGHLIGHTER
                                onAddStroke(
                                    InkStroke(
                                        points = activeStrokePoints.toList(),
                                        color = if (isHighlighter) tab.highlighterColor else tab.inkColor,
                                        widthRatio = if (isHighlighter) 0.024f else 0.0045f,
                                        isHighlighter = isHighlighter
                                    )
                                )
                            }
                            activeStrokePoints.clear()
                        },
                        onDragCancel = {
                            activeStrokePoints.clear()
                        }
                    )
                }
        ) {
            fun drawNormalizedStroke(points: List<Offset>, color: Color, widthRatio: Float, isHighlighter: Boolean) {
                if (points.size < 2) return
                val path = Path().apply {
                    moveTo(points.first().x * size.width, points.first().y * size.height)
                    for (i in 1 until points.size) {
                        lineTo(points[i].x * size.width, points[i].y * size.height)
                    }
                }
                drawPath(
                    path = path,
                    color = if (isHighlighter) color.copy(alpha = 0.36f) else color,
                    style = Stroke(
                        width = (widthRatio * size.width).coerceAtLeast(3f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    ),
                    blendMode = if (isHighlighter) BlendMode.Multiply else BlendMode.SrcOver
                )
            }

            committedStrokes.forEach { stroke ->
                drawNormalizedStroke(stroke.points, stroke.color, stroke.widthRatio, stroke.isHighlighter)
            }

            if (activeStrokePoints.size >= 2) {
                val isHighlighter = tab.inkTool == InkTool.HIGHLIGHTER
                drawNormalizedStroke(
                    points = activeStrokePoints,
                    color = if (isHighlighter) tab.highlighterColor else tab.inkColor,
                    widthRatio = if (isHighlighter) 0.024f else 0.0045f,
                    isHighlighter = isHighlighter
                )
            }
        }

        // Subtle page number chip in bottom-right corner
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "${pageIndex + 1}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

private fun readingThemeColorFilter(theme: ReadingTheme): ColorFilter? = when (theme) {
    ReadingTheme.DAY -> null
    ReadingTheme.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.95f, 0f, 0f, 0f, 6f,
                0f, 0.90f, 0f, 0f, 2f,
                0f, 0f, 0.78f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    ReadingTheme.DARK_INVERT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.88f, 0f, 0f, 234f,
                0f, 0f, -0.88f, 0f, 238f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    ReadingTheme.OLED_BLACK -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}
