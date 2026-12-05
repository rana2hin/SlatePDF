package com.slatepdf.reader.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slatepdf.reader.model.PaneId
import com.slatepdf.reader.ui.components.ReaderPane
import com.slatepdf.reader.viewmodel.WorkspaceViewModel

@Composable
fun WorkspaceScreen(
    viewModel: WorkspaceViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingTargetPane by remember { mutableStateOf(PaneId.LEFT) }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openPdfInPane(uri, pendingTargetPane)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissError()
        }
    }

    fun launchPicker(pane: PaneId) {
        pendingTargetPane = pane
        openPdfLauncher.launch(arrayOf("application/pdf"))
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (!uiState.immersiveMode) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "SlatePDF",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = if (uiState.isSplitScreen) "Split View" else "Tablet Reader",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalIconButton(onClick = { launchPicker(uiState.focusedPane) }) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = "Open PDF")
                            }

                            IconButton(
                                onClick = { viewModel.toggleSplitScreen() },
                                colors = if (uiState.isSplitScreen) {
                                    IconButtonDefaults.filledTonalIconButtonColors()
                                } else {
                                    IconButtonDefaults.iconButtonColors()
                                }
                            ) {
                                Icon(Icons.Rounded.VerticalSplit, contentDescription = "Toggle Side-by-Side Split Screen")
                            }

                            if (uiState.isSplitScreen) {
                                IconButton(onClick = { viewModel.swapPanes() }) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap Left and Right Panes")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val totalWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)

            if (!uiState.isSplitScreen) {
                ReaderPane(
                    paneState = uiState.leftPane,
                    isSplitScreen = false,
                    isFocused = true,
                    immersiveMode = uiState.immersiveMode,
                    recentDocuments = uiState.recentDocuments,
                    pdfEngine = viewModel.pdfEngine,
                    onFocusPane = { viewModel.setFocusedPane(PaneId.LEFT) },
                    onOpenNewPdf = { launchPicker(PaneId.LEFT) },
                    onOpenRecent = { viewModel.openPdfInPane(Uri.parse(it.uriString), PaneId.LEFT) },
                    onSelectTab = { viewModel.selectTab(PaneId.LEFT, it) },
                    onCloseTab = { viewModel.closeTab(PaneId.LEFT, it) },
                    onPageChanged = { tabId, page -> viewModel.updateCurrentPage(PaneId.LEFT, tabId, page) },
                    onToggleViewMode = { viewModel.toggleViewMode(PaneId.LEFT, it) },
                    onToggleCoverOffset = { viewModel.toggleCoverPageOffset(PaneId.LEFT, it) },
                    onCycleReadingTheme = { viewModel.cycleReadingTheme(PaneId.LEFT, it) },
                    onSetZoom = { tabId, scale -> viewModel.setZoomScale(PaneId.LEFT, tabId, scale) },
                    onToggleThumbnails = { viewModel.toggleThumbnails(PaneId.LEFT, it) },
                    onSetInkTool = { tabId, tool -> viewModel.setInkTool(PaneId.LEFT, tabId, tool) },
                    onSetInkColor = { tabId, color -> viewModel.setInkColor(PaneId.LEFT, tabId, color) },
                    onAddStroke = { tabId, page, stroke -> viewModel.addInkStroke(PaneId.LEFT, tabId, page, stroke) },
                    onUndoStroke = { tabId, page -> viewModel.undoInkStroke(PaneId.LEFT, tabId, page) },
                    onClearPageInk = { tabId, page -> viewModel.clearPageInk(PaneId.LEFT, tabId, page) },
                    onDuplicateToOtherPane = { viewModel.duplicateTabToOtherPane(PaneId.LEFT) },
                    onMoveToOtherPane = { viewModel.moveActiveTabToOtherPane(PaneId.LEFT) },
                    onToggleImmersive = { viewModel.toggleImmersiveMode() }
                )
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left Independent Tabbed Pane
                    ReaderPane(
                        paneState = uiState.leftPane,
                        isSplitScreen = true,
                        isFocused = uiState.focusedPane == PaneId.LEFT,
                        immersiveMode = uiState.immersiveMode,
                        recentDocuments = uiState.recentDocuments,
                        pdfEngine = viewModel.pdfEngine,
                        onFocusPane = { viewModel.setFocusedPane(PaneId.LEFT) },
                        onOpenNewPdf = { launchPicker(PaneId.LEFT) },
                        onOpenRecent = { viewModel.openPdfInPane(Uri.parse(it.uriString), PaneId.LEFT) },
                        onSelectTab = { viewModel.selectTab(PaneId.LEFT, it) },
                        onCloseTab = { viewModel.closeTab(PaneId.LEFT, it) },
                        onPageChanged = { tabId, page -> viewModel.updateCurrentPage(PaneId.LEFT, tabId, page) },
                        onToggleViewMode = { viewModel.toggleViewMode(PaneId.LEFT, it) },
                        onToggleCoverOffset = { viewModel.toggleCoverPageOffset(PaneId.LEFT, it) },
                        onCycleReadingTheme = { viewModel.cycleReadingTheme(PaneId.LEFT, it) },
                        onSetZoom = { tabId, scale -> viewModel.setZoomScale(PaneId.LEFT, tabId, scale) },
                        onToggleThumbnails = { viewModel.toggleThumbnails(PaneId.LEFT, it) },
                        onSetInkTool = { tabId, tool -> viewModel.setInkTool(PaneId.LEFT, tabId, tool) },
                        onSetInkColor = { tabId, color -> viewModel.setInkColor(PaneId.LEFT, tabId, color) },
                        onAddStroke = { tabId, page, stroke -> viewModel.addInkStroke(PaneId.LEFT, tabId, page, stroke) },
                        onUndoStroke = { tabId, page -> viewModel.undoInkStroke(PaneId.LEFT, tabId, page) },
                        onClearPageInk = { tabId, page -> viewModel.clearPageInk(PaneId.LEFT, tabId, page) },
                        onDuplicateToOtherPane = { viewModel.duplicateTabToOtherPane(PaneId.LEFT) },
                        onMoveToOtherPane = { viewModel.moveActiveTabToOtherPane(PaneId.LEFT) },
                        onToggleImmersive = { viewModel.toggleImmersiveMode() },
                        modifier = Modifier.weight(uiState.splitRatio)
                    )

                    // Draggable Split-Screen Divider Handle
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(12.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .pointerInput(totalWidthPx) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    viewModel.updateSplitRatio(dragAmount / totalWidthPx)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(48.dp)
                                .background(
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(4.dp)
                                )
                        )
                    }

                    // Right Independent Tabbed Pane
                    ReaderPane(
                        paneState = uiState.rightPane,
                        isSplitScreen = true,
                        isFocused = uiState.focusedPane == PaneId.RIGHT,
                        immersiveMode = uiState.immersiveMode,
                        recentDocuments = uiState.recentDocuments,
                        pdfEngine = viewModel.pdfEngine,
                        onFocusPane = { viewModel.setFocusedPane(PaneId.RIGHT) },
                        onOpenNewPdf = { launchPicker(PaneId.RIGHT) },
                        onOpenRecent = { viewModel.openPdfInPane(Uri.parse(it.uriString), PaneId.RIGHT) },
                        onSelectTab = { viewModel.selectTab(PaneId.RIGHT, it) },
                        onCloseTab = { viewModel.closeTab(PaneId.RIGHT, it) },
                        onPageChanged = { tabId, page -> viewModel.updateCurrentPage(PaneId.RIGHT, tabId, page) },
                        onToggleViewMode = { viewModel.toggleViewMode(PaneId.RIGHT, it) },
                        onToggleCoverOffset = { viewModel.toggleCoverPageOffset(PaneId.RIGHT, it) },
                        onCycleReadingTheme = { viewModel.cycleReadingTheme(PaneId.RIGHT, it) },
                        onSetZoom = { tabId, scale -> viewModel.setZoomScale(PaneId.RIGHT, tabId, scale) },
                        onToggleThumbnails = { viewModel.toggleThumbnails(PaneId.RIGHT, it) },
                        onSetInkTool = { tabId, tool -> viewModel.setInkTool(PaneId.RIGHT, tabId, tool) },
                        onSetInkColor = { tabId, color -> viewModel.setInkColor(PaneId.RIGHT, tabId, color) },
                        onAddStroke = { tabId, page, stroke -> viewModel.addInkStroke(PaneId.RIGHT, tabId, page, stroke) },
                        onUndoStroke = { tabId, page -> viewModel.undoInkStroke(PaneId.RIGHT, tabId, page) },
                        onClearPageInk = { tabId, page -> viewModel.clearPageInk(PaneId.RIGHT, tabId, page) },
                        onDuplicateToOtherPane = { viewModel.duplicateTabToOtherPane(PaneId.RIGHT) },
                        onMoveToOtherPane = { viewModel.moveActiveTabToOtherPane(PaneId.RIGHT) },
                        onToggleImmersive = { viewModel.toggleImmersiveMode() },
                        modifier = Modifier.weight(1f - uiState.splitRatio)
                    )
                }
            }
        }
    }
}
