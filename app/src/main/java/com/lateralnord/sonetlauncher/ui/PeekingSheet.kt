package com.lateralnord.sonetlauncher.ui

import androidx.compose.runtime.getValue
import com.lateralnord.sonetlauncher.ui.theme.popupContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Where the sheet can come to rest. */
private enum class SheetStop { Hidden, Peek, Expanded }

/** What a [PeekingSheet]'s content can do with the sheet. */
interface PeekingSheetScope {
    /** Marks where the sheet first opens to: just below this, with [space] under it. */
    fun Modifier.peekUpTo(space: Dp = 0.dp): Modifier

    /** Whether the sheet is (or is about to be) fully open, rather than part way. */
    val expanded: Boolean

    /** Opens the sheet fully. */
    fun expand()

    /** Slides the sheet away, then does [then] (which should stop showing the sheet). */
    fun closeThen(then: () -> Unit)
}

/**
 * A bottom sheet over the screen, in the same window, that first opens only part of the way,
 * to just below what the content marks with [PeekingSheetScope.peekUpTo]. The content can show
 * less while it's part way open: see [PeekingSheetScope.expanded]. Dragging it up opens it
 * fully, as tall as its content (scrolling if that doesn't fit). It can't be left anywhere
 * in between: it always settles at the nearest stop. Once fully open, dragging it down closes
 * it, without stopping part way again.
 *
 * With [startExpanded] it opens fully straight away instead.
 *
 * There's no dimming behind it. A tap above it, Back, or dragging it down closes it, and then
 * [onDismiss] is called.
 *
 * [onOpenness] follows how far it's open: from 0 (hidden) to 1 (where it first opens to, or
 * further), also while it's dragged.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeekingSheet(
    onDismiss: () -> Unit,
    shape: Shape,
    startExpanded: Boolean = false,
    onOpenness: (Float) -> Unit = {},
    content: @Composable PeekingSheetScope.() -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val state = remember { AnchoredDraggableState(SheetStop.Hidden) }
    val flingBehavior = AnchoredDraggableDefaults.flingBehavior(state)
    val scrollState = rememberScrollState()

    var sheetHeight by remember { mutableIntStateOf(0) }
    // From the sheet's top to where it first opens to.
    var peekHeight by remember { mutableFloatStateOf(Float.NaN) }
    // Once fully open, the sheet doesn't stop part way again.
    var expandedOnce by remember { mutableStateOf(startExpanded) }
    var shown by remember { mutableStateOf(false) }
    // What to do once the sheet has slid away: [onDismiss], or what [closeThen] was given.
    var afterClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    var done by remember { mutableStateOf(false) }

    fun close(then: () -> Unit) {
        afterClose = then
        scope.launch { state.animateTo(SheetStop.Hidden) }
    }

    // Opened, fully opened, or closed: when the sheet comes to rest.
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }.collect { stop ->
            when (stop) {
                SheetStop.Hidden -> if (shown && !done) {
                    done = true
                    (afterClose ?: onDismiss)()
                }
                SheetStop.Peek -> { shown = true; afterClose = null }
                SheetStop.Expanded -> { shown = true; afterClose = null; expandedOnce = true }
            }
        }
    }

    val currentOnOpenness by rememberUpdatedState(onOpenness)
    LaunchedEffect(state) {
        snapshotFlow {
            val hiddenAt = state.anchors.positionOf(SheetStop.Hidden)
            val openAt = state.anchors.positionOf(if (state.anchors.hasPositionFor(SheetStop.Peek)) SheetStop.Peek else SheetStop.Expanded)
            val openness = (hiddenAt - state.offset) / (hiddenAt - openAt)
            // Not a number before the sheet is laid out.
            if (openness.isNaN()) 0f else openness.coerceIn(0f, 1f)
        }.collect { currentOnOpenness(it) }
    }
    DisposableEffect(Unit) { onDispose { currentOnOpenness(0f) } }

    BackHandler { close(onDismiss) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fullHeight = constraints.maxHeight.toFloat()
        val navigationBarHeight = WindowInsets.navigationBars.getBottom(density).toFloat()
        // Never taller than the screen below the status bar.
        val maxSheetHeight = with(density) { (fullHeight - WindowInsets.statusBars.getTop(density)).toDp() }

        // The stops, wherever the sheet and its content are now.
        LaunchedEffect(fullHeight, sheetHeight, peekHeight, navigationBarHeight, expandedOnce) {
            if (sheetHeight == 0 || (peekHeight.isNaN() && !expandedOnce)) return@LaunchedEffect
            val expandedAt = fullHeight - sheetHeight
            // The navigation bar covers the bottom of the sheet: show that much more.
            val peekAt = fullHeight - peekHeight - navigationBarHeight
            val anchors = DraggableAnchors {
                SheetStop.Hidden at fullHeight
                // Only if it's lower down than fully open.
                if (!expandedOnce && peekAt > expandedAt) SheetStop.Peek at peekAt
                SheetStop.Expanded at expandedAt
            }
            val target = state.targetValue.takeIf { anchors.hasPositionFor(it) } ?: SheetStop.Expanded
            state.updateAnchors(anchors, target)
            // Then the first time, slide up from the bottom.
            if (!shown && afterClose == null && state.settledValue == SheetStop.Hidden) {
                state.animateTo(if (anchors.hasPositionFor(SheetStop.Peek)) SheetStop.Peek else SheetStop.Expanded)
            }
        }

        // Above the screen, so the home screen behind can't be used: a tap closes the sheet.
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close(onDismiss) } })

        var sheetCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var peekCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        var peekSpace by remember { mutableFloatStateOf(0f) }
        // Measured with the content scrolled to the top, as it is when the sheet opens.
        fun measurePeek() {
            val sheet = sheetCoords ?: return
            val marked = peekCoords ?: return
            if (scrollState.value != 0 || expandedOnce || !sheet.isAttached || !marked.isAttached) return
            peekHeight = sheet.localPositionOf(marked, Offset.Zero).y + marked.size.height + peekSpace
        }

        val sheetScope = remember(this) {
            object : PeekingSheetScope {
                override fun Modifier.peekUpTo(space: Dp): Modifier = onGloballyPositioned {
                    peekCoords = it
                    peekSpace = with(density) { space.toPx() }
                    measurePeek()
                }
                override val expanded: Boolean
                    get() = expandedOnce || state.targetValue == SheetStop.Expanded
                override fun expand() {
                    scope.launch { state.animateTo(SheetStop.Expanded) }
                }
                override fun closeThen(then: () -> Unit) = close(then)
            }
        }

        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.popupContainer,
            modifier = Modifier
                .offset { IntOffset(0, (if (state.offset.isNaN()) fullHeight else state.offset).roundToInt()) }
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .onSizeChanged { sheetHeight = it.height }
                .onGloballyPositioned { sheetCoords = it; measurePeek() }
                .nestedScroll(remember(state, flingBehavior) { SheetScrollConnection(state, flingBehavior) })
                .anchoredDraggable(state, Orientation.Vertical, flingBehavior = flingBehavior)
                .semantics {
                    if (state.currentValue == SheetStop.Peek) {
                        expand { sheetScope.expand(); true }
                    }
                    dismiss { close(onDismiss); true }
                },
        ) {
            Column(Modifier.verticalScroll(scrollState)) {
                sheetScope.content()
                // Behind the navigation bar, the sheet's colour carries on.
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

/**
 * Drags on the sheet's content move the sheet first, as far as it goes, and only then scroll
 * the content (when it doesn't fit); a fling settles the sheet at a stop.
 */
private class SheetScrollConnection(
    private val state: AnchoredDraggableState<SheetStop>,
    private val flingBehavior: TargetedFlingBehavior,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // Upwards: open the sheet further before scrolling its content.
        val delta = available.y
        return if (delta < 0 && source == NestedScrollSource.UserInput) Offset(0f, state.dispatchRawDelta(delta)) else Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // Downwards, once the content is at its top: move the sheet down.
        val delta = available.y
        return if (source == NestedScrollSource.UserInput && delta != 0f) Offset(0f, state.dispatchRawDelta(delta)) else Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val velocity = available.y
        // Not fully open yet: an upward fling opens the sheet, not the content.
        return if (velocity < 0 && state.requireOffset() > state.anchors.minPosition()) {
            fling(velocity)
            available
        } else Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        fling(available.y)
        return available
    }

    /** Settles the sheet at a stop, as a fling of the sheet itself would. */
    private suspend fun fling(velocity: Float) {
        state.anchoredDrag {
            val scrollScope = object : ScrollScope {
                override fun scrollBy(pixels: Float): Float {
                    val before = state.requireOffset()
                    dragTo(before + pixels)
                    return state.requireOffset() - before
                }
            }
            with(flingBehavior) { scrollScope.performFling(velocity) }
        }
    }
}
