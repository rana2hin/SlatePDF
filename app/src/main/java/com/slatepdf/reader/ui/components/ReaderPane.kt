package com.slatepdf.reader.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.West
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.slatepdf.reader.engine.PdfDocumentEngine
import com.slatepdf.reader.model.InkStroke
import com.slatepdf.reader.model.InkTool
import com.slatepdf.reader.model.PageViewMode
import com.slatepdf.reader.model.PaneId
import com.slatepdf.reader.model.PdfTab
import com.slatepdf.reader.model.ReaderPaneState
import com.slatepdf.reader.model.RecentDocument
import com.slatepdf.reader.model.buildPageSpreads
import kotlinx.coroutines.launch

@Composable
fun ReaderPane(
    paneState: ReaderPaneState,
    isSplitScreen: Boolean,
    isFocused: Boolean,
    immersiveMode: Boolean,
    recentDocuments: List<RecentDocument>,
    pdfEngine: PdfDocumentEngine,
    onFocusPane: () -> Unit,
    onOpenNewPdf: () -> Unit,
    onOpenRecent: (RecentDocument) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onPageChanged: (tabId: String, pageIndex: Int) -> Unit,
    onToggleViewMode: (tabId: String) -> Unit,
    onToggleCoverOffset: (tabId: String) -> Unit,
    onCycleReadingTheme: (tabId: String) -> Unit,
    onSetZoom: (tabId: String, scale: Float) -> Unit,
    onToggleThumbnails: (tabId: String) -> Unit,
    onSetInkTool: (tabId: String, tool: InkTool) -> Unit,
    onSetInkColor: (tabId: String, color: Color) -> Unit,
    onAddStroke: (tabId: String, pageIndex: Int, stroke: InkStroke) -> Unit,
    onUndoStroke: (tabId: String, pageIndex: Int) -> Unit,
    onClearPageInk: (tabId: String, pageIndex: Int) -> Unit,
    onDuplicateToOtherPane: () -> Unit,
    onMoveToOtherPane: () -> Unit,
    onToggleImmersive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = paneState.activeTab
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(enabled = !isFocused, onClick = onFocusPane)
    ) {
        if (!immersiveMode) {
            PdfTabStrip(
                tabs = paneState.tabs,
                activeTabId = activeTab?.id,
                isFocusedPane = isFocused,
                paneLabel = if (isSplitScreen) {
                    if (paneState.paneId == PaneId.LEFT) "LEFT" else "RIGHT"
                } else null,
                onSelectTab = {
                    onFocusPane()
                    onSelectTab(it)
                },
                onCloseTab = onCloseTab,
                onOpenNewTab = {
                    onFocusPane()
                    onOpenNewPdf()
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }

        if (activeTab == null) {
            EmptyPaneLibrary(
                paneLabel = if (isSplitScreen) {
                    if (paneState.paneId == PaneId.LEFT) "Left Split Pane" else "Right Split Pane"
                } else "SlatePDF Workspace",
                recentDocuments = recentDocuments,
                onOpenNewPdf = {
                    onFocusPane()
                    onOpenNewPdf()
                },
                onOpenRecent = {
                    onFocusPane()
                    onOpenRecent(it)
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            val listState = remember(activeTab.id) {
                LazyListState(firstVisibleItemIndex = activeTab.currentPage)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Collapsible Material 3 Supporting Pane for Page Thumbnails
                    AnimatedVisibility(
                        visible = activeTab.showThumbnails && !immersiveMode,
                        enter = slideInHorizontally { -it } + fadeIn(),
                        exit = slideOutHorizontally { -it } + fadeOut()
                    ) {
                        ThumbnailSidebar(
                            tab = activeTab,
                            pdfEngine = pdfEngine,
                            onSelectPage = { pageIdx ->
                                onPageChanged(activeTab.id, pageIdx)
                                scope.launch {
                                    val targetItem = if (activeTab.viewMode == PageViewMode.DUAL_SPREAD) {
                                        buildPageSpreads(activeTab.pageCount, activeTab.coverPageSeparate)
                                            .indexOfFirst { it.leftPageIndex == pageIdx || it.rightPageIndex == pageIdx }
                                            .coerceAtLeast(0)
                                    } else pageIdx
                                    listState.animateScrollToItem(targetItem)
                                }
                            }
                        )
                    }

                    PdfViewport(
                        tab = activeTab,
                        pdfEngine = pdfEngine,
                        listState = listState,
                        onVisiblePageChanged = { pageIdx ->
                            onPageChanged(activeTab.id, pageIdx)
                        },
                        onTapPage = {
                            onFocusPane()
                            onToggleImmersive()
                        },
                        onDoubleTapZoom = { nextScale ->
                            onSetZoom(activeTab.id, nextScale)
                        },
                        onAddStroke = { pageIdx, stroke ->
                            onAddStroke(activeTab.id, pageIdx, stroke)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Floating Material 3 Expressive Pill Control Bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = !immersiveMode,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    FloatingReaderToolbar(
                        tab = activeTab,
                        paneId = paneState.paneId,
                        isSplitScreen = isSplitScreen,
                        onToggleThumbnails = { onToggleThumbnails(activeTab.id) },
                        onToggleViewMode = { onToggleViewMode(activeTab.id) },
                        onToggleCoverOffset = { onToggleCoverOffset(activeTab.id) },
                        onCycleReadingTheme = { onCycleReadingTheme(activeTab.id) },
                        onZoomOut = { onSetZoom(activeTab.id, (activeTab.zoomScale - 0.25f).coerceAtLeast(1f)) },
                        onZoomIn = { onSetZoom(activeTab.id, (activeTab.zoomScale + 0.25f).coerceAtMost(4f)) },
                        onSetInkTool = { tool -> onSetInkTool(activeTab.id, tool) },
                        onSetInkColor = { color -> onSetInkColor(activeTab.id, color) },
                        onUndoStroke = { onUndoStroke(activeTab.id, activeTab.currentPage) },
                        onClearInk = { onClearPageInk(activeTab.id, activeTab.currentPage) },
                        onDuplicateToOtherPane = onDuplicateToOtherPane,
                        onMoveToOtherPane = onMoveToOtherPane,
                        onScrubPage = { targetPage ->
                            onPageChanged(activeTab.id, targetPage)
                            scope.launch {
                                val targetItem = if (activeTab.viewMode == PageViewMode.DUAL_SPREAD) {
                                    buildPageSpreads(activeTab.pageCount, activeTab.coverPageSeparate)
                                        .indexOfFirst { it.leftPageIndex == targetPage || it.rightPageIndex == targetPage }
                                        .coerceAtLeast(0)
                                } else targetPage
                                listState.scrollToItem(targetItem)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingReaderToolbar(
    tab: PdfTab,
    paneId: PaneId,
    isSplitScreen: Boolean,
    onToggleThumbnails: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleCoverOffset: () -> Unit,
    onCycleReadingTheme: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onSetInkTool: (InkTool) -> Unit,
    onSetInkColor: (Color) -> Unit,
    onUndoStroke: () -> Unit,
    onClearInk: () -> Unit,
    onDuplicateToOtherPane: () -> Unit,
    onMoveToOtherPane: () -> Unit,
    onScrubPage: (Int) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Ink color palette strip when Pen or Highlighter is active
        AnimatedVisibility(visible = tab.inkTool != InkTool.NONE) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val palette = if (tab.inkTool == InkTool.HIGHLIGHTER) {
                        listOf(Color(0xFFFFEB3B), Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFFF48FB1))
                    } else {
                        listOf(Color(0xFFD93025), Color(0xFF1A73E8), Color(0xFF188038), Color(0xFF1F1F1F))
                    }
                    palette.forEach { swatch ->
                        val activeColor = if (tab.inkTool == InkTool.HIGHLIGHTER) tab.highlighterColor else tab.inkColor
                        Surface(
                            onClick = { onSetInkColor(swatch) },
                            shape = CircleShape,
                            color = swatch,
                            border = if (activeColor == swatch) {
                                BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            },
                            modifier = Modifier.size(24.dp)
                        ) {}
                    }
                    IconButton(onClick = onUndoStroke, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Undo, contentDescription = "Undo stroke", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onClearInk, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear page ink", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleThumbnails,
                        colors = if (tab.showThumbnails) IconButtonDefaults.filledTonalIconButtonColors()
                        else IconButtonDefaults.iconButtonColors()
                    ) {
                        Icon(Icons.Rounded.GridView, contentDescription = "Page thumbnails")
                    }

                    IconButton(
                        onClick = onToggleViewMode,
                        colors = if (tab.viewMode == PageViewMode.DUAL_SPREAD) IconButtonDefaults.filledTonalIconButtonColors()
                        else IconButtonDefaults.iconButtonColors()
                    ) {
                        Icon(
                            imageVector = if (tab.viewMode == PageViewMode.DUAL_SPREAD) {
                                Icons.Rounded.AutoStories
                            } else {
                                Icons.Rounded.ViewStream
                            },
                            contentDescription = "Toggle Dual Page Spread"
                        )
                    }

                    if (tab.viewMode == PageViewMode.DUAL_SPREAD) {
                        IconButton(
                            onClick = onToggleCoverOffset,
                            colors = if (tab.coverPageSeparate) IconButtonDefaults.filledTonalIconButtonColors()
                            else IconButtonDefaults.iconButtonColors()
                        ) {
                            Icon(Icons.Rounded.FirstPage, contentDescription = "Toggle Cover Page Offset")
                        }
                    }

                    IconButton(onClick = onCycleReadingTheme) {
                        Icon(Icons.Rounded.Contrast, contentDescription = "Cycle Reading Theme")
                    }

                    IconButton(onClick = onZoomOut) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                    }
                    Text(
                        text = "${(tab.zoomScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(onClick = onZoomIn) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                    }

                    IconButton(
                        onClick = { onSetInkTool(InkTool.PEN) },
                        colors = if (tab.inkTool == InkTool.PEN) IconButtonDefaults.filledTonalIconButtonColors()
                        else IconButtonDefaults.iconButtonColors()
                    ) {
                        Icon(Icons.Rounded.Draw, contentDescription = "Pen tool")
                    }

                    IconButton(
                        onClick = { onSetInkTool(InkTool.HIGHLIGHTER) },
                        colors = if (tab.inkTool == InkTool.HIGHLIGHTER) IconButtonDefaults.filledTonalIconButtonColors()
                        else IconButtonDefaults.iconButtonColors()
                    ) {
                        Icon(Icons.Rounded.Brush, contentDescription = "Highlighter tool")
                    }

                    IconButton(onClick = onDuplicateToOtherPane) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate to Split Pane")
                    }

                    if (isSplitScreen) {
                        IconButton(onClick = onMoveToOtherPane) {
                            Icon(
                                imageVector = if (paneId == PaneId.LEFT) Icons.Rounded.East else Icons.Rounded.West,
                                contentDescription = "Move Tab to Other Pane"
                            )
                        }
                    }
                }

                if (tab.pageCount > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${tab.currentPage + 1} / ${tab.pageCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = tab.currentPage.toFloat(),
                            onValueChange = { onScrubPage(it.toInt()) },
                            valueRange = 0f..(tab.pageCount - 1).toFloat(),
                            modifier = Modifier.weight(1f).height(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThumbnailSidebar(
    tab: PdfTab,
    pdfEngine: PdfDocumentEngine,
    onSelectPage: (Int) -> Unit
) {
    val thumbListState = rememberLazyListState()
    Surface(
        modifier = Modifier
            .width(148.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp
    ) {
        LazyColumn(
            state = thumbListState,
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tab.pageCount, key = { "${tab.id}_thumb_$it" }) { pageIndex ->
                val isCurrent = pageIndex == tab.currentPage
                val bitmap by produceState<Bitmap?>(initialValue = null, tab.uri, pageIndex) {
                    value = pdfEngine.renderPage(tab.uri, pageIndex, targetWidthPx = 220, isThumbnail = true)
                }

                Surface(
                    onClick = { onSelectPage(pageIndex) },
                    shape = RoundedCornerShape(10.dp),
                    border = if (isCurrent) {
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    },
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(6.dp)
                    ) {
                        val bmp = bitmap
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.72f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White)
                        ) {
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Thumbnail ${pageIndex + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Page ${pageIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPaneLibrary(
    paneLabel: String,
    recentDocuments: List<RecentDocument>,
    onOpenNewPdf: () -> Unit,
    onOpenRecent: (RecentDocument) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.PictureAsPdf,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = paneLabel,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Open a PDF to start reading in single page, dual-page spread, or side-by-side split view.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onOpenNewPdf, shape = RoundedCornerShape(24.dp)) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open PDF Document")
        }

        if (recentDocuments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Recently Opened",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(0.75f)
            ) {
                recentDocuments.take(5).forEach { doc ->
                    Surface(
                        onClick = { onOpenRecent(doc) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = doc.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
