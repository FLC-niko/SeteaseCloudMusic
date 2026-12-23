package com.example.seteasecloudmusic.core.ui.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class AdaptiveSectionScope {
    internal val sections = mutableListOf<MusicSection>()
    fun item(key: Any? = null, fullSpan: Boolean = false, content: @Composable () -> Unit) {
        sections += MusicSection(key ?: "section_${sections.size}", fullSpan, content)
    }
}

internal class MusicSection(val key: Any, val fullSpan: Boolean, val content: @Composable () -> Unit)

/** 按窗口宽度自动在单列与双列网格之间重排的分区列表容器，并在列数变化时保留阅读锚点。 */
@Composable
fun AdaptiveSectionColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: AdaptiveSectionScope.() -> Unit
) {
    val scope = AdaptiveSectionScope().apply(content)
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    var anchorOffset by rememberSaveable { mutableIntStateOf(0) }
    var restoring by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier) {
        // 双列自适应断点：可用宽度 >= 720.dp 时切为双列排布
        val columns = if (maxWidth >= 720.dp) 2 else 1
        val rows = mutableListOf<List<MusicSection>>()
        var pending = mutableListOf<MusicSection>()
        scope.sections.forEach { section ->
            if (section.fullSpan) {
                if (pending.isNotEmpty()) rows += pending.toList()
                pending = mutableListOf()
                rows += listOf(section)
            } else {
                pending += section
                if (pending.size == columns) { rows += pending.toList(); pending.clear() }
            }
        }
        if (pending.isNotEmpty()) rows += pending.toList()

        // 按区块 key 而非行号保存滚动锚点，避免窗口列数变化导致定位偏移
        LaunchedEffect(columns, scope.sections.map { it.key }) {
            restoring = true
            val saved = anchor
            if (saved != null) {
                val row = rows.indexOfFirst { group -> group.any { it.key.toString() == saved } }
                if (row >= 0) state.scrollToItem(row, anchorOffset)
            }
            restoring = false
        }
        LaunchedEffect(state) {
            var previous: Pair<String?, Int>? = null
            snapshotFlow {
                val current = state.layoutInfo.visibleItemsInfo.firstOrNull()?.key?.toString() to state.firstVisibleItemScrollOffset
                current to state.isScrollInProgress
            }.collect { (current, scrolling) ->
                val changed = previous != null && current != previous
                if (!restoring && current.first != null && (anchor == null || changed || scrolling)) {
                    anchor = current.first
                    anchorOffset = current.second
                }
                previous = current
            }
        }
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = verticalArrangement
        ) {
            items(rows, key = { it.first().key }) { row ->
                if (row.first().fullSpan || columns == 1) row.first().content()
                else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { section -> Box(Modifier.weight(1f)) { key(section.key) { section.content() } } }
                    if (row.size < columns) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
