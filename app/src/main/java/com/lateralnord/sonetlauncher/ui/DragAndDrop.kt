package com.lateralnord.sonetlauncher.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.lateralnord.sonetlauncher.data.AppEntry

/** Something an app can be dropped on: in the main list, or a round button's slot. */
sealed interface DropTarget {
    /** A round button's slot in the bottom right corner, from the bottom (0) up. */
    data class Slot(val index: Int) : DropTarget
    data class App(val key: String) : DropTarget
    data class Group(val id: String) : DropTarget
    /** A main-list section, by the id of the divider above it (null for the first section). */
    data class Section(val dividerId: String?) : DropTarget
    /**
     * The space between two sections (above the one with divider [beforeDividerId]), or
     * between the last app and the first folder (null): dropping here makes a new section.
     */
    data class NewSection(val beforeDividerId: String?) : DropTarget
    /** The space above the first app: dropping here makes a new section at the top. */
    data object NewFirstSection : DropTarget
}

/**
 * Drag-and-drop state for the main list, while an app is being dragged.
 * Rows register their on-screen bounds with [dropTarget]; while an app is dragged,
 * [hovered] is the target under the finger.
 */
@Stable
class DragState(private val moveThresholdPx: Float) {
    var dragging by mutableStateOf<AppEntry?>(null)
        private set
    /** Finger position in root (screen) coordinates. */
    var pointer by mutableStateOf(Offset.Zero)
        private set
    /** True once the finger moved far enough for this to count as a drag, not a press. */
    var moved by mutableStateOf(false)
        private set
    /** The app, group or gap between sections under the finger. */
    var hovered by mutableStateOf<DropTarget?>(null)
        private set
    /**
     * The main-list section the dragged app would land in, shown live in the list. It sticks
     * while the finger is over something that isn't a section edge (another app's middle,
     * a folder, empty space), so the list doesn't jump back and forth.
     */
    var targetSection by mutableStateOf<DropTarget.Section?>(null)
        private set

    private var start = Offset.Zero
    private var ownSection: DropTarget? = null
    private var slotsOnly = false
    private val bounds = HashMap<DropTarget, Rect>()
    private val edgeTargets = HashMap<DropTarget, DropTarget>()

    /**
     * Starts dragging [app], which currently sits in [section]. With [slotsOnly] (a hidden app),
     * only the round buttons' slots count as targets: the list doesn't make room for it.
     */
    fun start(app: AppEntry, position: Offset, section: DropTarget.Section?, slotsOnly: Boolean = false) {
        cancel()
        dragging = app
        ownSection = section
        this.slotsOnly = slotsOnly
        targetSection = section
        start = position
        pointer = position
    }

    fun move(position: Offset) {
        pointer = position
        if (!moved && (position - start).getDistance() > moveThresholdPx) moved = true
        updateHover()
    }

    /**
     * Re-checks the target under the finger, e.g. after the list auto-scrolls. Near the top
     * or bottom edge of a row that has an edge target (an app row's section), the edge target
     * wins, so dropping between apps moves the app to that section and dropping onto an app
     * groups the two.
     */
    fun updateHover() {
        val app = dragging
        if (!moved || app == null) {
            hovered = null
            return
        }
        hovered = null
        val self = DropTarget.App(app.key)
        // The round buttons float over the list, so their slots come first.
        val (target, rect) = bounds.entries.firstOrNull { (target, rect) -> target is DropTarget.Slot && rect.contains(pointer) }
            ?: bounds.entries.firstOrNull { (_, rect) -> !slotsOnly && rect.contains(pointer) }
            ?: return
        val edge = edgeTargets[target]
        val margin = rect.height / 4
        val nearEdge = pointer.y < rect.top + margin || pointer.y > rect.bottom - margin
        val result = when {
            edge != null && (nearEdge || target == self) -> edge
            target == self -> null
            else -> target
        }
        if (result is DropTarget.Section) targetSection = result else hovered = result
    }

    /**
     * Ends an app drag and returns where the app was dropped (an app, folder, or its new
     * section), or null if it wasn't really dragged.
     */
    fun finish(): Pair<AppEntry, DropTarget?>? {
        val result = dragging?.takeIf { moved }?.let { it to (hovered ?: targetSection?.takeUnless { t -> t == ownSection }) }
        cancel()
        return result
    }

    fun cancel() {
        dragging = null
        ownSection = null
        slotsOnly = false
        targetSection = null
        moved = false
        hovered = null
    }

    /** Where [target]'s row is on screen, if it's currently laid out. */
    fun boundsOf(target: DropTarget): Rect? = bounds[target]

    internal fun register(target: DropTarget, rect: Rect) { bounds[target] = rect }

    internal fun setEdge(target: DropTarget, edge: DropTarget?) {
        if (edge != null) edgeTargets[target] = edge else edgeTargets.remove(target)
    }

    internal fun unregister(target: DropTarget) {
        bounds.remove(target)
        edgeTargets.remove(target)
    }
}

/**
 * Marks a row as a drop target, tracking its position as the list scrolls. [edge], if given,
 * is the target for the row's top and bottom quarters. [extendBelowPx] and [extendAbovePx] make
 * the target reach further down or up than the row itself, e.g. into empty space around the list.
 */
@Composable
fun Modifier.dropTarget(
    state: DragState,
    target: DropTarget,
    edge: DropTarget? = null,
    extendBelowPx: Float = 0f,
    extendAbovePx: Float = 0f,
): Modifier {
    DisposableEffect(state, target) { onDispose { state.unregister(target) } }
    DisposableEffect(state, target, edge) {
        state.setEdge(target, edge)
        onDispose { }
    }
    return onGloballyPositioned {
        if (extendBelowPx == 0f && extendAbovePx == 0f) {
            state.register(target, it.boundsInRoot())
        } else {
            // Not boundsInRoot: that's clipped, and empty (Rect.Zero) for a row with no height.
            val top = it.positionInRoot()
            state.register(
                target,
                Rect(top.x, top.y - extendAbovePx, top.x + it.size.width, top.y + it.size.height + extendBelowPx),
            )
        }
    }
}

/**
 * Long press for rows that only have a menu. [onLongPress] fires as soon as the press is
 * recognised (open the menu then, see [LocalMenuFingerDown]); [onEnd] when the finger lifts
 * or the gesture is cancelled.
 */
@Composable
fun Modifier.longPress(key: Any, onLongPress: () -> Unit, onEnd: () -> Unit): Modifier =
    longPressDrag(key, onLongPress = { onLongPress() }, onDrag = {}, onRelease = onEnd, onCancel = onEnd)

/**
 * Long press then (optionally) drag. [onLongPress] fires when the press is recognised and
 * [onDrag] for each move, both with root coordinates; [onRelease] or [onCancel] ends it.
 * All events after the long press are consumed, so a plain tap handler on the same row
 * (placed *before* this modifier) doesn't fire on release. A touch the system cancels ends in
 * [onCancel], not [onRelease], so it never drops anything.
 */
@Composable
fun Modifier.longPressDrag(
    key: Any,
    onLongPress: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
): Modifier {
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnCancel by rememberUpdatedState(onCancel)
    val holder = remember { CoordinatesHolder() }

    return onGloballyPositioned { holder.coordinates = it }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                longPress.consume()
                currentOnLongPress(holder.toRoot(longPress.position))
                var released = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == longPress.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            // When the system cancels the touch, Compose sends a synthetic "up"
                            // that is already consumed. Only a real lift of the finger is a drop.
                            released = !change.isConsumed
                            event.changes.forEach { it.consume() }
                            break
                        }
                        event.changes.forEach { it.consume() }
                        currentOnDrag(holder.toRoot(change.position))
                    }
                } finally {
                    if (released) currentOnRelease() else currentOnCancel()
                }
            }
        }
}

/** Where the main list's rows are on screen, so a press can tell whether it landed on one. */
class OccupiedAreas {
    private val areas = HashMap<Any, Rect>()
    internal fun set(key: Any, rect: Rect) { areas[key] = rect }
    internal fun remove(key: Any) { areas.remove(key) }
    operator fun contains(point: Offset): Boolean = areas.values.any { it.contains(point) }
}

/** Marks this row as occupied space in [areas], tracking it as the list scrolls. */
@Composable
fun Modifier.occupies(areas: OccupiedAreas, key: Any): Modifier {
    DisposableEffect(areas, key) { onDispose { areas.remove(key) } }
    return onGloballyPositioned { areas.set(key, it.boundsInRoot()) }
}

/**
 * Long press on empty space: anywhere not inside [areas]. Scrolling cancels it. As with
 * [longPress], [onLongPress] fires as soon as the press is recognised, with the position (in
 * root coordinates) where it happened, and [onEnd] when the finger lifts.
 */
@Composable
fun Modifier.longPressOnEmptySpace(
    areas: OccupiedAreas,
    onLongPress: (Offset) -> Unit,
    onEnd: () -> Unit,
): Modifier {
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnEnd by rememberUpdatedState(onEnd)
    val holder = remember { CoordinatesHolder() }
    return onGloballyPositioned { holder.coordinates = it }
        .pointerInput(areas) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val position = holder.toRoot(down.position)
                if (position in areas) return@awaitEachGesture
                val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                currentOnLongPress(position)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == longPress.id } ?: break
                        event.changes.forEach { it.consume() }
                        if (change.changedToUpIgnoreConsumed()) break
                    }
                } finally {
                    currentOnEnd()
                }
            }
        }
}

private class CoordinatesHolder {
    var coordinates: LayoutCoordinates? = null
    fun toRoot(local: Offset): Offset =
        coordinates?.takeIf { it.isAttached }?.localToRoot(local) ?: local
}
