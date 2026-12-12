package com.lateralnord.sonetlauncher.ui

import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.os.Process
import android.util.SizeF
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.ContentScale
import android.content.Context
import android.os.Build
import android.widget.RemoteViews
import android.view.View
import android.appwidget.AppWidgetHostView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.lateralnord.sonetlauncher.data.AppListStyle
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.abs
import kotlin.math.ceil
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.MainSection
import com.lateralnord.sonetlauncher.data.PlacedWidget
import com.lateralnord.sonetlauncher.data.WidgetSlot
import com.lateralnord.sonetlauncher.system.WidgetHost
import com.lateralnord.sonetlauncher.system.WidgetView

// Widgets are a little wider than the app names, and set apart from the rows around them.
private val WidgetHorizontalPadding = 20.dp
val WidgetVerticalPadding = 16.dp
// Home screen cell sizes, by Android's widget sizing guide for phones in portrait: n cells
// take n * cell - 16dp.
private val CellHeight = 118.dp
private val CellWidth = 100.dp
private val CellInset = 16.dp

/** How many cells a widget needs to be at least [size]. */
private fun cellsFor(size: Dp, cell: Dp): Int = ceil((size + CellInset) / cell).toInt().coerceAtLeast(1)

/** The size of [cells] cells together. */
private fun cellsSize(cells: Int, cell: Dp): Dp = cell * cells - CellInset
private val MinWidgetHeight = 56.dp
private const val PressedScale = 0.97f

/**
 * The places widgets can sit, top to bottom, for the list as shown: above the first app,
 * above each divider, and at the end.
 */
fun widgetSlots(main: List<MainSection>): List<String> =
    listOf(WidgetSlot.TOP) +
        main.drop(1).mapNotNull { it.dividerId?.let(WidgetSlot::beforeDivider) } +
        WidgetSlot.BOTTOM

/** Where [widget] is shown: its slot, or the end of the list if that slot is gone (e.g. its divider was removed). */
fun effectiveSlot(widget: PlacedWidget, slots: List<String>): String =
    if (widget.slot in slots) widget.slot else WidgetSlot.BOTTOM

/**
 * Where a widget goes that's added from a press on empty space at [y] (root coordinates): above
 * the first app or below the last one if the press was there, otherwise the nearest gap between
 * sections, or end of the list, that's on screen. [bounds] are the positions of the list's items
 * under their [WidgetBoundsKeys].
 */
fun emptySpaceSlot(y: Float, slots: List<String>, bounds: Map<String, Rect>): String {
    val start = bounds[WidgetBoundsKeys.START_GAP]?.top
    val end = bounds[WidgetBoundsKeys.CONTENT_END]?.top
    // With the end of the apps scrolled out of view, the list's end tells which side it's on.
    val below = if (end != null) y >= end else bounds[WidgetBoundsKeys.LIST_END] != null
    if (below) return WidgetSlot.BOTTOM
    if (start != null && y <= start) return WidgetSlot.TOP
    val places = slots.mapNotNull { slot ->
        val at = when (slot) {
            WidgetSlot.TOP -> start
            WidgetSlot.BOTTOM -> end
            else -> bounds[WidgetBoundsKeys.slotEnd(slot)]?.center?.y
        }
        at?.let { slot to it }
    }
    return places.minByOrNull { (_, at) -> abs(at - y) }?.first ?: WidgetSlot.TOP
}

/** The widgets shown in [slot], in order. */
fun List<PlacedWidget>.inSlot(slot: String, slots: List<String>): List<PlacedWidget> =
    filter { effectiveSlot(it, slots) == slot }

/** Where a dragged widget would land: at [index] among the other widgets in [slot]. */
data class WidgetDrop(val slot: String, val index: Int)

/**
 * The place to drop widget [draggedId] nearest to [y] (root coordinates), and the y where
 * that place is: before one of the widgets in a slot, or after the last one. [bounds] are the
 * list items on screen (see [WidgetBoundsKeys]); places scrolled out of view are skipped.
 */
fun nearestWidgetDrop(
    widgets: List<PlacedWidget>,
    draggedId: Int,
    slots: List<String>,
    bounds: Map<String, Rect>,
    y: Float,
): Pair<WidgetDrop, Float>? {
    var best: Pair<WidgetDrop, Float>? = null
    fun consider(drop: WidgetDrop, at: Float?) {
        if (at == null) return
        if (best == null || abs(at - y) < abs(best!!.second - y)) best = drop to at
    }
    for (slot in slots) {
        val inSlot = widgets.inSlot(slot, slots)
        val others = inSlot.filter { it.id != draggedId }
        // The end of a place: where the next part of the list starts.
        val end = bounds[WidgetBoundsKeys.slotEnd(slot)]?.top
        others.forEachIndexed { k, other -> consider(WidgetDrop(slot, k), bounds[WidgetBoundsKeys.widget(other.id)]?.top) }
        consider(WidgetDrop(slot, others.size), end)
        // Where the dragged widget is now counts as a place too: dropping there changes nothing.
        val own = inSlot.indexOfFirst { it.id == draggedId }
        if (own >= 0) consider(WidgetDrop(slot, own), bounds[WidgetBoundsKeys.widget(draggedId)]?.top)
    }
    return best
}

/** [widgets] with widget [draggedId] moved to [drop]. */
fun applyWidgetDrop(widgets: List<PlacedWidget>, draggedId: Int, drop: WidgetDrop, slots: List<String>): List<PlacedWidget> {
    val dragged = widgets.firstOrNull { it.id == draggedId }?.copy(slot = drop.slot) ?: return widgets
    val rest = widgets.filterNot { it.id == draggedId }.map {
        // Settle widgets shown at the end because their divider is gone, so they stay put.
        if (effectiveSlot(it, slots) != it.slot) it.copy(slot = WidgetSlot.BOTTOM) else it
    }
    val others = rest.inSlot(drop.slot, slots)
    val at = others.getOrNull(drop.index)?.let(rest::indexOf)
        ?: others.lastOrNull()?.let { rest.indexOf(it) + 1 }
        ?: rest.size
    return rest.toMutableList().apply { add(at, dragged) }
}

/** Keys for the list items whose positions widget dragging needs. */
object WidgetBoundsKeys {
    const val START_GAP = "start-gap"
    const val LIST_END = "list-end"
    /** Just below the last app or folder, above any widgets at the bottom. */
    const val CONTENT_END = "content-end"
    fun widget(id: Int) = "widget:$id"
    fun divider(id: String) = "divider:$id"

    /** The item right after [slot]'s widgets. */
    fun slotEnd(slot: String): String = when {
        slot == WidgetSlot.TOP -> START_GAP
        slot == WidgetSlot.BOTTOM -> LIST_END
        else -> divider(slot.removePrefix(WidgetSlot.beforeDivider("")))
    }
}

/**
 * Records this item's position (unclipped, in root coordinates) in [bounds] under [key], for
 * as long as it's on screen.
 */
@Composable
fun Modifier.tracked(bounds: MutableMap<String, Rect>, key: String, onPlaced: (Rect) -> Unit = {}): Modifier {
    DisposableEffect(bounds, key) { onDispose { bounds.remove(key) } }
    return onGloballyPositioned {
        val p = it.positionInRoot()
        val rect = Rect(p.x, p.y, p.x + it.size.width, p.y + it.size.height)
        bounds[key] = rect
        onPlaced(rect)
    }
}

/**
 * A widget in the list: full width unless the user made it narrower, in which case it sits
 * on the left or in the middle, like the app names (Launcher preferences). A long press is
 * reported to [onLongPress] (which starts [resizing]); the widget itself handles every other
 * touch. While [resizing], a frame shows around it, with an X in the top right corner that
 * removes it ([onRemove]) and handles where the widget can change size: dragging the top or
 * bottom handle changes its height, a side handle its width, and letting go saves the size
 * ([onResize], in dp; null means the default: full width, or the widget's own height).
 */
@Composable
fun WidgetRow(
    widget: PlacedWidget,
    info: AppWidgetProviderInfo,
    host: WidgetHost,
    onLongPress: (x: Float, y: Float) -> Unit,
    onLongPressMove: (x: Float, y: Float) -> Unit,
    onLongPressEnd: (cancelled: Boolean) -> Unit,
    pressed: Boolean,
    // While dragged: how far to draw the widget from its place, following the finger.
    dragOffset: () -> Float,
    resizing: Boolean,
    onRemove: () -> Unit,
    frameColor: Color,
    onResize: (width: Float?, height: Float?) -> Unit,
    onFrameBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    // For the widget itself, not the whole row: the row is full width, the widget may not be.
    widgetModifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val view = remember(widget.id, context) {
        (host.host.createView(context, widget.id, info) as WidgetView).apply { setPadding(0, 0, 0, 0) }
    }
    view.onLongPress = onLongPress
    view.onLongPressMove = onLongPressMove
    view.onLongPressEnd = onLongPressEnd

    val centered = LocalAppListStyle.current == AppListStyle.Centered
    val heights = widgetHeightRange(info)
    // The size while a handle is being dragged; saved, and cleared, once the new size is stored.
    var dragHeight by remember(widget.id) { mutableStateOf<Dp?>(null) }
    var dragWidth by remember(widget.id) { mutableStateOf<Dp?>(null) }
    LaunchedEffect(widget.height, widget.width) { dragHeight = null; dragWidth = null }
    val height = (dragHeight ?: widget.height?.dp ?: defaultWidgetHeight(info)).coerceIn(heights.start, heights.endInclusive)
    val resizingNow = dragHeight != null || dragWidth != null

    // Tell the widget how much room it has, so it can pick a layout to suit; not on every
    // step of a resize, only once it settles.
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(size, resizingNow) {
        if (size == IntSize.Zero || resizingNow) return@LaunchedEffect
        val w = with(density) { size.width.toDp().value }
        val h = with(density) { size.height.toDp().value }
        view.updateAppWidgetSize(Bundle(), listOf(SizeF(w, h)))
    }

    val scale by animateFloatAsState(if (pressed) PressedScale else 1f, tween(120), label = "widgetPressScale")
    val corner = dimensionResource(android.R.dimen.system_app_widget_background_radius)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .padding(horizontal = WidgetHorizontalPadding, vertical = WidgetVerticalPadding),
        contentAlignment = if (centered) Alignment.TopCenter else Alignment.TopStart,
    ) {
        // As wide as there's room for, at most.
        val available = maxWidth
        val widths = widgetWidthRange(info, available)
        val width = (dragWidth ?: widget.width?.dp ?: available).coerceIn(widths.start, widths.endInclusive)
        Box(
            widgetModifier
                .width(width)
                .onGloballyPositioned { onFrameBounds(it.boundsInRoot()) }
                // The resize frame, just outside the widget's edge.
                .drawWithContent {
                    drawContent()
                    if (resizing) {
                        val inset = FrameInset.toPx()
                        drawRoundRect(
                            color = frameColor,
                            topLeft = Offset(-inset, -inset),
                            size = Size(size.width + 2 * inset, size.height + 2 * inset),
                            cornerRadius = CornerRadius((corner + FrameInset).toPx()),
                            style = Stroke(FrameWidth.toPx()),
                        )
                    }
                }
        ) {
            AndroidView(
                factory = { view.also { (it.parent as? android.view.ViewGroup)?.removeView(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationY = dragOffset() }
                    // Rounded like widgets on other home screens; the system says how round.
                    .clip(RoundedCornerShape(corner))
                    .onSizeChanged { size = it },
            )
            if (resizing) {
                fun dragVertically(dy: Dp) {
                    dragHeight = ((dragHeight ?: height) + dy).coerceIn(heights.start, heights.endInclusive)
                }
                // Centered, the widget grows on both sides, so the handle keeps up with the finger.
                fun dragHorizontally(dx: Dp) {
                    val grow = if (centered) dx * 2 else dx
                    dragWidth = ((dragWidth ?: width) + grow).coerceIn(widths.start, widths.endInclusive)
                }
                fun end() {
                    if (dragHeight == null && dragWidth == null) return
                    val w = dragWidth ?: width
                    // Within a hair of the full width counts as full width, so it keeps filling the row.
                    onResize(if (w >= available - 1.dp) null else w.value, dragHeight?.value ?: widget.height)
                }
                val edge = HandleTouchSize / 2 + FrameInset
                if (canResizeVertically(info)) {
                    ResizeHandle(frameColor, Modifier.align(Alignment.TopCenter).offset(y = -edge), onDrag = { _, dy -> dragVertically(-dy) }, onEnd = ::end)
                    ResizeHandle(frameColor, Modifier.align(Alignment.BottomCenter).offset(y = edge), onDrag = { _, dy -> dragVertically(dy) }, onEnd = ::end)
                }
                if (canResizeHorizontally(info)) {
                    // On the left, the widget's left edge stays put, so only the right side has a handle.
                    if (centered) {
                        ResizeHandle(frameColor, Modifier.align(Alignment.CenterStart).offset(x = -edge), onDrag = { dx, _ -> dragHorizontally(-dx) }, onEnd = ::end)
                    }
                    ResizeHandle(frameColor, Modifier.align(Alignment.CenterEnd).offset(x = edge), onDrag = { dx, _ -> dragHorizontally(dx) }, onEnd = ::end)
                }
                // On the frame's top right corner.
                RemoveButton(
                    color = frameColor,
                    onClick = onRemove,
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = HandleTouchSize / 2 + FrameInset, y = -(HandleTouchSize / 2 + FrameInset)),
                )
            }
        }
    }
}

private val FrameInset = 6.dp
private val FrameWidth = 2.dp
private val HandleTouchSize = 48.dp
private val HandleSize = 16.dp
private val RemoveButtonSize = 28.dp

/** A round X button on the resize frame: removes the widget. */
@Composable
private fun RemoveButton(color: Color, onClick: () -> Unit, modifier: Modifier) {
    // The X is cut out of the circle in the colour behind the frame's text: dark on light text.
    val cross = if (color.luminance() > 0.5f) Color.Black else Color.White
    val removeLabel = stringResource(R.string.remove_widget)
    Box(
        modifier
            .size(HandleTouchSize)
            .systemGestureExclusion()
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = removeLabel },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(RemoveButtonSize)) {
            drawCircle(color)
            val arm = size.minDimension * 0.18f
            val stroke = 2.dp.toPx()
            drawLine(cross, center + Offset(-arm, -arm), center + Offset(arm, arm), stroke, StrokeCap.Round)
            drawLine(cross, center + Offset(-arm, arm), center + Offset(arm, -arm), stroke, StrokeCap.Round)
        }
    }
}

/**
 * A round handle on the resize frame. Reports how far the finger moved, in dp, measured on
 * the screen: the handle itself moves as the widget changes size, so its own coordinates won't do.
 */
@Composable
private fun ResizeHandle(color: Color, modifier: Modifier, onDrag: (dx: Dp, dy: Dp) -> Unit, onEnd: () -> Unit) {
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    // The gesture below outlives recompositions: always call the latest handlers.
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnEnd by rememberUpdatedState(onEnd)
    Box(
        modifier
            .size(HandleTouchSize)
            // Side handles sit near the screen edge: keep the system's back swipe from taking them.
            .systemGestureExclusion()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var last = origin + down.position
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val now = origin + change.position
                        with(density) { currentOnDrag((now.x - last.x).toDp(), (now.y - last.y).toDp()) }
                        last = now
                        change.consume()
                    }
                    currentOnEnd()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(HandleSize)
                .background(color, CircleShape)
        )
    }
}

/** Whether the widget lets itself be made narrower or wider. */
fun canResizeHorizontally(info: AppWidgetProviderInfo): Boolean =
    info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0

/** How narrow and how wide the widget may be made: as the widget declares it, within [available]. */
@Composable
private fun widgetWidthRange(info: AppWidgetProviderInfo, available: Dp): ClosedRange<Dp> {
    val density = LocalDensity.current
    val max = if (info.maxResizeWidth > 0) with(density) { info.maxResizeWidth.toDp() }.coerceAtMost(available) else available
    // Not coerceIn: a widget can declare limits that contradict each other (or the screen), and
    // that must not crash the home screen. The maximum wins.
    val min = with(density) { (if (info.minResizeWidth > 0) info.minResizeWidth else info.minWidth).toDp() }
        .coerceAtLeast(MinWidgetHeight)
        .coerceAtMost(max)
    return min..max
}

/** Whether the widget lets itself be made taller or shorter. */
fun canResizeVertically(info: AppWidgetProviderInfo): Boolean =
    info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0

/**
 * The widget's default height: as many launcher rows as it takes. Widgets are designed for
 * launcher cells, and laid out any shorter their content gets cut off.
 */
@Composable
private fun defaultWidgetHeight(info: AppWidgetProviderInfo): Dp {
    val density = LocalDensity.current
    val minimum = with(density) { info.minHeight.toDp() }
    val rows = if (info.targetCellHeight > 0) info.targetCellHeight else cellsFor(minimum, CellHeight)
    // One-row widgets (search bars and the like) are made to fit their minimum height.
    val fromCells = if (rows > 1) cellsSize(rows, CellHeight) else 0.dp
    return maxOf(minimum, fromCells, MinWidgetHeight)
}

/** How short and how tall the widget may be made, as the widget declares it (within reason). */
@Composable
private fun widgetHeightRange(info: AppWidgetProviderInfo): ClosedRange<Dp> {
    val density = LocalDensity.current
    // Within Sonet's own limits even if the widget asks for more, so the range is never empty.
    val min = with(density) { (if (info.minResizeHeight > 0) info.minResizeHeight else info.minHeight).toDp() }
        .coerceIn(MinWidgetHeight, MaxWidgetHeight)
    val declaredMax = if (info.maxResizeHeight > 0) with(density) { info.maxResizeHeight.toDp() } else MaxWidgetHeight
    val max = declaredMax.coerceIn(min, MaxWidgetHeight)
    return min..max
}

private val MaxWidgetHeight = 640.dp

private class WidgetChoice(val info: AppWidgetProviderInfo, val label: String, val appName: String) {
    /** Kept once loaded, so scrolling back to the widget shows it at once. */
    var preview: WidgetPreview? by mutableStateOf(null)
}

/** Every widget there is to pick, grouped by app. Asks the system a lot: not for the main thread. */
private fun loadWidgetChoices(context: Context, host: WidgetHost): List<WidgetChoice> {
    val pm = context.packageManager
    return host.availableWidgets().map { (info, app) ->
        val appName = app?.let { pm.getApplicationLabel(it).toString() } ?: info.provider.packageName
        WidgetChoice(info = info, label = info.loadLabel(pm), appName = appName)
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, WidgetChoice::appName).thenBy(String.CASE_INSENSITIVE_ORDER, WidgetChoice::label))
}

/** What the picker shows for a widget, best first. */
private sealed interface WidgetPreview {
    /** A live layout of the widget, as the app generated it (Android 15+) or designed it. */
    class Layout(val views: RemoteViews) : WidgetPreview
    /** The layout the widget designed for its preview, set as the initial layout in [info]. */
    class InitialLayout(val info: AppWidgetProviderInfo) : WidgetPreview
    /** A picture of the widget. */
    class Picture(val image: ImageBitmap) : WidgetPreview
    /** No preview at all: the app's icon stands in. */
    class Icon(val image: ImageBitmap?) : WidgetPreview
}

/** Can take long, when the system is busy: not for the main thread. */
private fun loadWidgetPreview(context: Context, host: WidgetHost, info: AppWidgetProviderInfo): WidgetPreview {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
        info.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0
    ) {
        runCatching {
            host.manager.getWidgetPreview(info.provider, info.profile, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        }.getOrNull()?.let { return WidgetPreview.Layout(it) }
    }
    if (info.previewLayout != 0) {
        // [RemoteViews] can only be made here for personal apps. For others, the widget's view
        // can still show the layout, as the one it starts with.
        if (info.profile != Process.myUserHandle()) {
            return WidgetPreview.InitialLayout(info.clone().apply { initialLayout = info.previewLayout })
        }
        return WidgetPreview.Layout(RemoteViews(info.provider.packageName, info.previewLayout))
    }
    val dpi = context.resources.displayMetrics.densityDpi
    runCatching { info.loadPreviewImage(context, dpi)?.toBitmap()?.asImageBitmap() }.getOrNull()
        ?.let { return WidgetPreview.Picture(it) }
    return WidgetPreview.Icon(runCatching { info.loadIcon(context, dpi)?.toBitmap()?.asImageBitmap() }.getOrNull())
}

/**
 * Every widget on the phone, grouped by app, shown as a preview of the widget itself, to pick
 * one to add: two rows that scroll sideways, for the top of the preferences sheet.
 * [contentPadding] lets the rows reach the sheet's edges while starting in line with the rest.
 */
@Composable
fun WidgetShelf(
    host: WidgetHost,
    onPick: (AppWidgetProviderInfo) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Null until loaded, in the background: the shelf's space is kept free meanwhile.
    val loaded by produceState<List<WidgetChoice>?>(null) {
        value = withContext(Dispatchers.IO) { loadWidgetChoices(context, host) }
    }
    val choices = loaded.orEmpty()
    if (loaded?.isEmpty() == true) {
        Text(stringResource(R.string.no_widgets), modifier.padding(contentPadding).padding(vertical = 16.dp))
        return
    }
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier = modifier.height(ShelfCellHeight * 2 + ShelfGap),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(ShelfGap),
        horizontalArrangement = Arrangement.spacedBy(ShelfGap),
    ) {
        items(choices, key = { it.info.provider.flattenToString() + it.info.profile }) { choice ->
            WidgetPreviewItem(choice, host) { onPick(choice.info) }
        }
    }
}

/**
 * One widget in the shelf: its preview, centred in a cell. Previews are laid out at the
 * size the widget will have when added, then scaled down to fit the cell, so they look like
 * the real thing in miniature. The cell is empty (but can be picked) until the preview has
 * loaded, in the background; then it fades in.
 */
@Composable
private fun WidgetPreviewItem(choice: WidgetChoice, host: WidgetHost, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val info = choice.info
    LaunchedEffect(choice) {
        if (choice.preview == null) choice.preview = withContext(Dispatchers.IO) { loadWidgetPreview(context, host, info) }
    }
    val shown by animateFloatAsState(if (choice.preview != null) 1f else 0f, label = "preview")
    val corner = dimensionResource(android.R.dimen.system_app_widget_background_radius)
    val height = defaultWidgetHeight(info)
    // Widgets on the home screen get the screen's width, less its side margins, at most.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp - WidgetHorizontalPadding * 2
    BoxWithConstraints(
        Modifier
            .size(ShelfCellWidth, ShelfCellHeight)
            .clip(RoundedCornerShape(corner))
            .clickable(onClick = onClick)
            // Read out as the widget's name, not as whatever the preview happens to show.
            .clearAndSetSemantics { contentDescription = choice.label; role = Role.Button }
            .graphicsLayer { alpha = shown },
        contentAlignment = Alignment.Center,
    ) {
        val preview = choice.preview ?: return@BoxWithConstraints
        // As wide as it asks to be, by default; never wider than the home screen.
        val minimumWidth = with(density) { info.minWidth.toDp() }
        val columns = if (info.targetCellWidth > 0) info.targetCellWidth else cellsFor(minimumWidth, CellWidth)
        val wanted = maxOf(minimumWidth, cellsSize(columns, CellWidth))
        val homeWidth = if (wanted > 0.dp) wanted.coerceAtMost(screenWidth) else screenWidth
        // The widget, made once, and how big its content wants to be at that size: some draw
        // at a fixed size larger than what launchers give them, and would be cut off.
        val hostView = remember(choice) {
            if (preview !is WidgetPreview.Layout && preview !is WidgetPreview.InitialLayout) null else {
                AppWidgetHostView(context).apply {
                    setPadding(0, 0, 0, 0)
                    setAppWidget(View.NO_ID, (preview as? WidgetPreview.InitialLayout)?.info ?: info)
                    // Its size, as on the home screen, so a layout made for several sizes shows
                    // the one that fits.
                    updateAppWidgetSize(Bundle(), listOf(SizeF(homeWidth.value, height.value)))
                    updateAppWidget((preview as? WidgetPreview.Layout)?.views)
                    // Only a picture: the sheet takes every touch.
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
            }
        }
        val natural = remember(hostView) {
            hostView?.let {
                val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                runCatching { it.measure(unspecified, unspecified) }
                with(density) { DpSize(it.measuredWidth.toDp(), it.measuredHeight.toDp()) }
            }
        }
        // Laid out at least as big as its content wants, then scaled down. Within reason: some
        // content wants to be far wider than any screen (a line of text that would wrap or be
        // cut short), and then the home screen's width will do. Lists want to be as tall as all
        // their items, and are cut off on the home screen anyway: never taller than wide.
        val naturalWidth = natural?.width?.takeIf { it <= screenWidth * 1.5f }
        val width = maxOf(homeWidth, naturalWidth ?: 0.dp)
        val layoutHeight = maxOf(height, natural?.height?.coerceAtMost(width) ?: 0.dp)
        // Shrunk to fit the cell, never enlarged.
        val scale = minOf(1f, maxWidth / width, maxHeight / layoutHeight)
        when (preview) {
            is WidgetPreview.Layout, is WidgetPreview.InitialLayout -> Box(Modifier.size(width * scale, layoutHeight * scale), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        // Laid out full size, then drawn smaller.
                        .requiredSize(width, layoutHeight)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(RoundedCornerShape(corner))
                ) {
                AndroidView(factory = { hostView!! }, modifier = Modifier.fillMaxSize())
                }
                // Above the widget's own views, so a tap picks the widget instead of reaching them.
                Box(Modifier.matchParentSize().pointerInput(Unit) {})
            }
            is WidgetPreview.Picture -> Image(
                preview.image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.widthIn(max = minOf(width, maxWidth)).heightIn(max = maxHeight),
            )
            is WidgetPreview.Icon -> Box(Modifier.size(width * scale, height * scale), contentAlignment = Alignment.Center) {
                preview.image?.let { Image(it, contentDescription = null, modifier = Modifier.size(48.dp)) }
            }
        }
    }
}

// One widget's cell in the shelf (its preview is scaled to fit inside).
// Narrow enough that on a phone a third column peeks in, showing that the shelf scrolls.
private val ShelfCellWidth = 152.dp
private val ShelfCellHeight = 140.dp
private val ShelfGap = 4.dp
