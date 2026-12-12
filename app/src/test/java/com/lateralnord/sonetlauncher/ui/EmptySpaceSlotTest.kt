package com.lateralnord.sonetlauncher.ui

import androidx.compose.ui.geometry.Rect
import com.lateralnord.sonetlauncher.data.WidgetSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class EmptySpaceSlotTest {
    private val between = WidgetSlot.beforeDivider("b")
    private val slots = listOf(WidgetSlot.TOP, between, WidgetSlot.BOTTOM)
    private val bounds = mapOf(
        WidgetBoundsKeys.START_GAP to Rect(0f, 100f, 400f, 100f),
        WidgetBoundsKeys.divider("b") to Rect(0f, 490f, 400f, 510f),
        WidgetBoundsKeys.CONTENT_END to Rect(0f, 900f, 400f, 900f),
        WidgetBoundsKeys.LIST_END to Rect(0f, 900f, 400f, 900f),
    )

    private fun slotAt(y: Float, bounds: Map<String, Rect> = this.bounds) = emptySpaceSlot(y, slots, bounds)

    @Test fun `above and below the apps`() {
        assertEquals(WidgetSlot.TOP, slotAt(20f))
        assertEquals(WidgetSlot.BOTTOM, slotAt(950f))
    }

    @Test fun `beside an app, the nearest gap`() {
        assertEquals(WidgetSlot.TOP, slotAt(200f))
        assertEquals(between, slotAt(400f))
        assertEquals(between, slotAt(650f))
        assertEquals(WidgetSlot.BOTTOM, slotAt(800f))
    }

    @Test fun `only what's on screen counts`() {
        assertEquals(between, slotAt(150f, mapOf(WidgetBoundsKeys.divider("b") to Rect(0f, 490f, 400f, 510f))))
        assertEquals(WidgetSlot.TOP, slotAt(150f, emptyMap()))
        assertEquals(WidgetSlot.BOTTOM, slotAt(150f, mapOf(WidgetBoundsKeys.LIST_END to Rect(0f, 900f, 400f, 900f))))
    }
}
