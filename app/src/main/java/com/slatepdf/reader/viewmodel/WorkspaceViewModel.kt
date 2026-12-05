package com.slatepdf.reader.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.slatepdf.reader.engine.NativePdfEngine
import com.slatepdf.reader.engine.PdfDocumentEngine
import com.slatepdf.reader.model.InkStroke
import com.slatepdf.reader.model.InkTool
import com.slatepdf.reader.model.PageViewMode
import com.slatepdf.reader.model.PaneId
import com.slatepdf.reader.model.PdfTab
import com.slatepdf.reader.model.ReaderPaneState
import com.slatepdf.reader.model.ReadingTheme
import com.slatepdf.reader.model.RecentDocument
import com.slatepdf.reader.model.WorkspaceUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WorkspaceViewModel(application: Application) : AndroidViewModel(application) {

    val pdfEngine: PdfDocumentEngine = NativePdfEngine()

    private val prefs = application.getSharedPreferences("slate_pdf_recents", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        WorkspaceUiState(recentDocuments = loadRecents())
    )
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

    fun openPdfInPane(uri: Uri, targetPane: PaneId = _uiState.value.focusedPane) {
        val context = getApplication<Application>()
        // Persist read permission so recent files reopen cleanly across app restarts
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val title = resolveFileName(context, uri)
        viewModelScope.launch {
            try {
                val pageCount = pdfEngine.openDocument(context, uri)
                val newTab = PdfTab(
                    uri = uri,
                    title = title,
                    pageCount = pageCount
                )

                _uiState.update { state ->
                    val updatedState = when (targetPane) {
                        PaneId.LEFT -> state.copy(
                            focusedPane = PaneId.LEFT,
                            leftPane = state.leftPane.copy(
                                tabs = state.leftPane.tabs + newTab,
                                activeTabId = newTab.id
                            )
                        )
                        PaneId.RIGHT -> state.copy(
                            isSplitScreen = true,
                            focusedPane = PaneId.RIGHT,
                            rightPane = state.rightPane.copy(
                                tabs = state.rightPane.tabs + newTab,
                                activeTabId = newTab.id
                            )
                        )
                    }
                    updatedState.copy(
                        recentDocuments = recordRecent(uri.toString(), title),
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Could not open PDF: ${e.localizedMessage ?: "Unsupported or protected file"}")
                }
            }
        }
    }

    fun selectTab(paneId: PaneId, tabId: String) {
        _uiState.update { state ->
            updatePane(state, paneId) { pane ->
                pane.copy(activeTabId = tabId)
            }.copy(focusedPane = paneId)
        }
    }

    fun closeTab(paneId: PaneId, tabId: String) {
        val currentPane = if (paneId == PaneId.LEFT) _uiState.value.leftPane else _uiState.value.rightPane
        val closingTab = currentPane.tabs.firstOrNull { it.id == tabId } ?: return

        viewModelScope.launch {
            pdfEngine.releaseDocument(closingTab.uri)
        }

        _uiState.update { state ->
            val updated = updatePane(state, paneId) { pane ->
                val idx = pane.tabs.indexOfFirst { it.id == tabId }
                val remaining = pane.tabs.filterNot { it.id == tabId }
                val nextActive = when {
                    remaining.isEmpty() -> null
                    pane.activeTabId != tabId -> pane.activeTabId
                    else -> remaining[idx.coerceAtMost(remaining.lastIndex)].id
                }
                pane.copy(tabs = remaining, activeTabId = nextActive)
            }
            // If right pane becomes empty, collapse split screen cleanly if left pane has tabs
            if (paneId == PaneId.RIGHT && updated.rightPane.tabs.isEmpty() && updated.leftPane.tabs.isNotEmpty()) {
                updated.copy(isSplitScreen = false, focusedPane = PaneId.LEFT)
            } else {
                updated
            }
        }
    }

    fun toggleSplitScreen() {
        _uiState.update { state ->
            val nextSplit = !state.isSplitScreen
            state.copy(
                isSplitScreen = nextSplit,
                focusedPane = if (!nextSplit) PaneId.LEFT else state.focusedPane
            )
        }
    }

    fun updateSplitRatio(deltaFraction: Float) {
        _uiState.update { state ->
            state.copy(splitRatio = (state.splitRatio + deltaFraction).coerceIn(0.30f, 0.70f))
        }
    }

    fun swapPanes() {
        _uiState.update { state ->
            val newLeft = state.rightPane.copy(paneId = PaneId.LEFT)
            val newRight = state.leftPane.copy(paneId = PaneId.RIGHT)
            state.copy(
                leftPane = newLeft,
                rightPane = newRight,
                focusedPane = if (state.focusedPane == PaneId.LEFT) PaneId.RIGHT else PaneId.LEFT
            )
        }
    }

    /**
     * Duplicate the active tab of one pane into the other pane so the user can view
     * two different pages of the same PDF side-by-side.
     */
    fun duplicateTabToOtherPane(sourcePane: PaneId) {
        val tab = (if (sourcePane == PaneId.LEFT) _uiState.value.leftPane else _uiState.value.rightPane).activeTab
            ?: return
        val destPane = if (sourcePane == PaneId.LEFT) PaneId.RIGHT else PaneId.LEFT
        openPdfInPane(tab.uri, destPane)
    }

    /**
     * Move a tab from one split pane to the other pane.
     */
    fun moveActiveTabToOtherPane(sourcePane: PaneId) {
        val src = if (sourcePane == PaneId.LEFT) _uiState.value.leftPane else _uiState.value.rightPane
        val tab = src.activeTab ?: return
        val destPane = if (sourcePane == PaneId.LEFT) PaneId.RIGHT else PaneId.LEFT

        _uiState.update { state ->
            val withoutTab = updatePane(state, sourcePane) { pane ->
                val remaining = pane.tabs.filterNot { it.id == tab.id }
                pane.copy(tabs = remaining, activeTabId = remaining.lastOrNull()?.id)
            }
            updatePane(withoutTab, destPane) { pane ->
                pane.copy(tabs = pane.tabs + tab, activeTabId = tab.id)
            }.copy(isSplitScreen = true, focusedPane = destPane)
        }
    }

    fun setFocusedPane(paneId: PaneId) {
        _uiState.update { it.copy(focusedPane = paneId) }
    }

    fun toggleImmersiveMode() {
        _uiState.update { it.copy(immersiveMode = !it.immersiveMode) }
    }

    fun updateCurrentPage(paneId: PaneId, tabId: String, pageIndex: Int) {
        updateTab(paneId, tabId) { tab ->
            tab.copy(currentPage = pageIndex.coerceIn(0, (tab.pageCount - 1).coerceAtLeast(0)))
        }
    }

    fun toggleViewMode(paneId: PaneId, tabId: String) {
        updateTab(paneId, tabId) { tab ->
            val nextMode = if (tab.viewMode == PageViewMode.SINGLE_CONTINUOUS) {
                PageViewMode.DUAL_SPREAD
            } else {
                PageViewMode.SINGLE_CONTINUOUS
            }
            tab.copy(viewMode = nextMode)
        }
    }

    fun toggleCoverPageOffset(paneId: PaneId, tabId: String) {
        updateTab(paneId, tabId) { tab ->
            tab.copy(coverPageSeparate = !tab.coverPageSeparate)
        }
    }

    fun cycleReadingTheme(paneId: PaneId, tabId: String) {
        updateTab(paneId, tabId) { tab ->
            val values = ReadingTheme.entries
            val next = values[(values.indexOf(tab.readingTheme) + 1) % values.size]
            tab.copy(readingTheme = next)
        }
    }

    fun setZoomScale(paneId: PaneId, tabId: String, scale: Float) {
        updateTab(paneId, tabId) { tab ->
            tab.copy(zoomScale = scale.coerceIn(1f, 4f))
        }
    }

    fun toggleThumbnails(paneId: PaneId, tabId: String) {
        updateTab(paneId, tabId) { tab ->
            tab.copy(showThumbnails = !tab.showThumbnails)
        }
    }

    fun setInkTool(paneId: PaneId, tabId: String, tool: InkTool) {
        updateTab(paneId, tabId) { tab ->
            val nextTool = if (tab.inkTool == tool) InkTool.NONE else tool
            tab.copy(inkTool = nextTool)
        }
    }

    fun setInkColor(paneId: PaneId, tabId: String, color: Color) {
        updateTab(paneId, tabId) { tab ->
            if (tab.inkTool == InkTool.HIGHLIGHTER) {
                tab.copy(highlighterColor = color)
            } else {
                tab.copy(inkColor = color)
            }
        }
    }

    fun addInkStroke(paneId: PaneId, tabId: String, pageIndex: Int, stroke: InkStroke) {
        updateTab(paneId, tabId) { tab ->
            val existing = tab.strokesByPage[pageIndex].orEmpty()
            tab.copy(strokesByPage = tab.strokesByPage + (pageIndex to (existing + stroke)))
        }
    }

    fun undoInkStroke(paneId: PaneId, tabId: String, pageIndex: Int) {
        updateTab(paneId, tabId) { tab ->
            val existing = tab.strokesByPage[pageIndex].orEmpty()
            if (existing.isEmpty()) tab
            else tab.copy(strokesByPage = tab.strokesByPage + (pageIndex to existing.dropLast(1)))
        }
    }

    fun clearPageInk(paneId: PaneId, tabId: String, pageIndex: Int) {
        updateTab(paneId, tabId) { tab ->
            tab.copy(strokesByPage = tab.strokesByPage - pageIndex)
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun updatePane(
        state: WorkspaceUiState,
        paneId: PaneId,
        transform: (ReaderPaneState) -> ReaderPaneState
    ): WorkspaceUiState = when (paneId) {
        PaneId.LEFT -> state.copy(leftPane = transform(state.leftPane))
        PaneId.RIGHT -> state.copy(rightPane = transform(state.rightPane))
    }

    private fun updateTab(paneId: PaneId, tabId: String, transform: (PdfTab) -> PdfTab) {
        _uiState.update { state ->
            updatePane(state, paneId) { pane ->
                pane.copy(
                    tabs = pane.tabs.map { tab ->
                        if (tab.id == tabId) transform(tab) else tab
                    }
                )
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
    }

    private fun loadRecents(): List<RecentDocument> {
        val raw = prefs.getString("recents_v1", "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size >= 3) {
                RecentDocument(
                    uriString = parts[0],
                    title = parts[1],
                    lastOpenedEpochMs = parts[2].toLongOrNull() ?: 0L
                )
            } else null
        }.sortedByDescending { it.lastOpenedEpochMs }
    }

    private fun recordRecent(uriString: String, title: String): List<RecentDocument> {
        val now = System.currentTimeMillis()
        val updated = (listOf(RecentDocument(uriString, title.replace("|", " "), now)) +
            _uiState.value.recentDocuments.filterNot { it.uriString == uriString }).take(12)
        val encoded = updated.joinToString("\n") { "${it.uriString}|${it.title}|${it.lastOpenedEpochMs}" }
        prefs.edit().putString("recents_v1", encoded).apply()
        return updated
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch {
            pdfEngine.releaseAll()
        }
    }
}
