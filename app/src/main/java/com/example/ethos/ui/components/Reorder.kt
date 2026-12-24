package com.example.ethos.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ethos.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Drag & drop for a part of a LazyColumn. Holds its own copy of the list while dragging, so the order
 * follows the finger; [onDrop] gets the final order once.
 */
class ReorderState<T>(
    val listState: LazyListState,
    private val scope: CoroutineScope,
    private val key: (T) -> Any,
    private var source: List<T>,
    private val onDrop: (List<T>) -> Unit,
) {
    var items by mutableStateOf(source)
        private set
    private var draggedKey by mutableStateOf<Any?>(null)
    /** Where the top edge of the dragged item should be, in list coordinates. */
    private var dragTop by mutableFloatStateOf(0f)
    private var settlingKey by mutableStateOf<Any?>(null)
    private var settleOffset by mutableFloatStateOf(0f)

    val isDragging: Boolean get() = draggedKey != null

    fun isDragged(item: T) = draggedKey == key(item)
    internal fun isRaised(item: T) = key(item).let { it == draggedKey || it == settlingKey }

    internal fun setSource(list: List<T>) {
        source = list
        if (!isDragging) items = list
    }

    private fun info(k: Any?): LazyListItemInfo? = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == k }

    internal fun translation(item: T): Float = when (val k = key(item)) {
        draggedKey -> info(k)?.let { dragTop - it.offset } ?: 0f
        settlingKey -> settleOffset
        else -> 0f
    }

    internal fun start(item: T) {
        val k = key(item)
        dragTop = (info(k) ?: return).offset.toFloat()
        settlingKey = null
        draggedKey = k
    }

    internal fun drag(delta: Float) {
        if (!isDragging) return
        dragTop += delta
        swapIfNeeded()
    }

    internal fun end() {
        val k = draggedKey ?: return
        settleOffset = info(k)?.let { dragTop - it.offset } ?: 0f
        settlingKey = k
        draggedKey = null
        if (items.map(key) == source.map(key)) items = source else onDrop(items)
        scope.launch {
            animate(settleOffset, 0f) { value, _ -> if (settlingKey == k) settleOffset = value }
            if (settlingKey == k) settlingKey = null
        }
    }

    private fun swapIfNeeded() {
        val dragged = info(draggedKey) ?: return
        val from = items.indexOfFirst { key(it) == draggedKey }
        val bottom = dragTop + dragged.size
        // Compare with the layout and the list: right after a swap the layout is still the old one.
        val target = items.indices.firstOrNull { i ->
            val other = info(key(items[i])) ?: return@firstOrNull false
            val middle = other.offset + other.size / 2f
            (i > from && other.index > dragged.index && bottom > middle) ||
                (i < from && other.index < dragged.index && dragTop < middle)
        } ?: return
        // Without this the list would keep its first item in place and scroll along with it.
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        items = items.moved(from, if (target > from) from + 1 else from - 1)
    }

    /** Scrolls while the dragged item is held against the top or bottom edge. */
    internal suspend fun autoScroll(maxStep: Float) {
        while (isDragging) {
            withFrameNanos { }
            val layout = listState.layoutInfo
            val size = info(draggedKey)?.size ?: continue
            val above = layout.viewportStartOffset - dragTop
            val below = dragTop + size - layout.viewportEndOffset
            val step = when {
                above > 0 -> -(above / 6).coerceAtMost(maxStep)
                below > 0 -> (below / 6).coerceAtMost(maxStep)
                else -> 0f
            }
            if (step != 0f && listState.scrollBy(step) != 0f) swapIfNeeded()
        }
    }

    /** One step up (-1) or down (+1), for accessibility services. */
    internal fun step(item: T, delta: Int): Boolean {
        val from = items.indexOfFirst { key(it) == key(item) }
        if (from < 0 || from + delta !in items.indices) return false
        items = items.moved(from, from + delta)
        onDrop(items)
        return true
    }
}

internal fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

@Composable
fun <T> rememberReorderState(source: List<T>, key: (T) -> Any, onDrop: (List<T>) -> Unit): ReorderState<T> {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentOnDrop by rememberUpdatedState(onDrop)
    val state = remember { ReorderState(listState, scope, key, source) { currentOnDrop(it) } }
    LaunchedEffect(source) { state.setSource(source) }
    LaunchedEffect(state.isDragging) { state.autoScroll(maxStep = 40f) }
    return state
}

/** Makes a list item movable: hold it anywhere, or pull its [DragHandle]. */
@Composable
fun <T> LazyItemScope.reorderableItem(state: ReorderState<T>, item: T): Modifier {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(item)
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)
    val raised = state.isRaised(item)
    return Modifier
        .then(if (raised) Modifier.zIndex(1f) else Modifier.animateItem())
        .graphicsLayer {
            translationY = state.translation(item)
            if (state.isDragged(item)) {
                shadowElevation = 8.dp.toPx()
                shape = RoundedCornerShape(16.dp)
            }
        }
        .semantics {
            customActions = listOf(
                CustomAccessibilityAction(up) { state.step(item, -1) },
                CustomAccessibilityAction(down) { state.step(item, 1) },
            )
        }
        .pointerInput(state) {
            detectDragGesturesAfterLongPress(
                onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); state.start(current) },
                onDragEnd = state::end,
                onDragCancel = state::end,
            ) { change, amount -> change.consume(); state.drag(amount.y) }
        }
}

/** Grip dots; dragging them moves the item right away, without holding first. */
@Composable
fun <T> DragHandle(state: ReorderState<T>, item: T, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(item)
    val color = MaterialTheme.colorScheme.outline
    Box(
        modifier.size(width = 32.dp, height = 48.dp).pointerInput(state) {
            detectDragGestures(
                onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); state.start(current) },
                onDragEnd = state::end,
                onDragCancel = state::end,
            ) { change, amount -> change.consume(); state.drag(amount.y) }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 10.dp, height = 18.dp)) {
            val r = 1.5.dp.toPx()
            for (x in listOf(r, size.width - r)) for (y in listOf(r, size.height / 2, size.height - r)) {
                drawCircle(color, r, Offset(x, y))
            }
        }
    }
}
