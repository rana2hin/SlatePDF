package com.slatepdf.reader.model

import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class PaneId {
    LEFT,
    RIGHT
}

enum class PageViewMode {
    SINGLE_CONTINUOUS,
    DUAL_SPREAD
}

enum class ReadingTheme {
    DAY,
    SEPIA,
    DARK_INVERT,
    OLED_BLACK
}

enum class InkTool {
    NONE,
    PEN,
    HIGHLIGHTER
}

data class InkStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<Offset>, // Normalized 0f..1f coordinates on the page
    val color: Color,
    val widthRatio: Float,    // Stroke width relative to page width
    val isHighlighter: Boolean
)

data class RecentDocument(
    val uriString: String,
    val title: String,
    val lastOpenedEpochMs: Long
)

data class PdfTab(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val title: String,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val viewMode: PageViewMode = PageViewMode.SINGLE_CONTINUOUS,
    val coverPageSeparate: Boolean = true,
    val readingTheme: ReadingTheme = ReadingTheme.DAY,
    val zoomScale: Float = 1f,
    val showThumbnails: Boolean = false,
    val inkTool: InkTool = InkTool.NONE,
    val inkColor: Color = Color(0xFFD93025),
    val highlighterColor: Color = Color(0xFFFFEB3B),
    val strokesByPage: Map<Int, List<InkStroke>> = emptyMap()
)

data class ReaderPaneState(
    val paneId: PaneId,
    val tabs: List<PdfTab> = emptyList(),
    val activeTabId: String? = null
) {
    val activeTab: PdfTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
}

data class WorkspaceUiState(
    val isSplitScreen: Boolean = false,
    val splitRatio: Float = 0.5f,
    val focusedPane: PaneId = PaneId.LEFT,
    val immersiveMode: Boolean = false,
    val leftPane: ReaderPaneState = ReaderPaneState(PaneId.LEFT),
    val rightPane: ReaderPaneState = ReaderPaneState(PaneId.RIGHT),
    val recentDocuments: List<RecentDocument> = emptyList(),
    val errorMessage: String? = null
)

data class PageSpread(
    val spreadIndex: Int,
    val leftPageIndex: Int,
    val rightPageIndex: Int?
)

fun buildPageSpreads(pageCount: Int, coverPageSeparate: Boolean): List<PageSpread> {
    if (pageCount <= 0) return emptyList()
    val spreads = mutableListOf<PageSpread>()
    var page = 0
    if (coverPageSeparate) {
        spreads.add(PageSpread(spreadIndex = 0, leftPageIndex = 0, rightPageIndex = null))
        page = 1
    }
    while (page < pageCount) {
        val right = if (page + 1 < pageCount) page + 1 else null
        spreads.add(PageSpread(spreadIndex = spreads.size, leftPageIndex = page, rightPageIndex = right))
        page += 2
    }
    return spreads
}
