package com.lateralnord.sonetlauncher.ui

import android.os.SystemClock
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

/**
 * Nested-scroll hook for the app list: a downward drag that *starts* while the list is
 * already at the top opens the notification shade as soon as it has travelled
 * [thresholdPx], while the finger is still down, so the shade appears without waiting
 * for the swipe to end. [onThresholdReached] runs first (for haptics).
 * Dragging the list back up to the top and continuing does not count, so a fast
 * scroll-to-top doesn't accidentally open the shade.
 */
class SwipeDownToOpenShade(
    private val listState: LazyListState,
    private val thresholdPx: Float,
    private val onThresholdReached: () -> Unit,
    private val onTrigger: () -> Unit,
) : NestedScrollConnection {
    private var gestureActive = false
    private var startedAtTop = false
    private var pulled = 0f
    private var firedAt = 0L

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        // The open shade takes over the touch, so the list may never see this gesture end.
        // Treat input arriving well after the shade opened as a new gesture.
        if (firedAt != 0L && SystemClock.uptimeMillis() - firedAt > NewGestureAfterMs) reset()
        if (!gestureActive) {
            gestureActive = true
            startedAtTop = !listState.canScrollBackward
            pulled = 0f
        }
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || !startedAtTop) return Offset.Zero
        if (available.y > 0f) {
            pulled += available.y
            if (firedAt == 0L && pulled >= thresholdPx) {
                firedAt = SystemClock.uptimeMillis()
                onThresholdReached()
                onTrigger()
            }
            // Consume it so the list doesn't show the stretch overscroll effect.
            return Offset(0f, available.y)
        }
        if (consumed.y < 0f) startedAtTop = false // user scrolled into the list instead
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        reset()
        return Velocity.Zero
    }

    private fun reset() {
        gestureActive = false
        firedAt = 0L
    }

    private companion object {
        const val NewGestureAfterMs = 500L
    }
}
