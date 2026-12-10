package com.lateralnord.sonetlauncher.system

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.hypot

/**
 * Sonet's connection to the system's widgets: hands out widget ids and creates the views
 * that show them. Widget views are [WidgetView]s, which add a long press on top of whatever
 * the widget itself does with touches.
 */
class WidgetHost(context: Context) {
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context)

    val host: AppWidgetHost = object : AppWidgetHost(context.applicationContext, HOST_ID) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
            WidgetView(context)
    }

    /** The widget's details, or null if its app is gone. */
    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** Whether the widget asks to be set up before it's placed (e.g. "which city?"). */
    fun needsConfiguration(info: AppWidgetProviderInfo): Boolean =
        info.configure != null &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL == 0

    /** Releases ids the system holds for this launcher that aren't in [keep], e.g. left over from an interrupted add. */
    fun deleteAllExcept(keep: Set<Int>) {
        host.appWidgetIds.filterNot { it in keep }.forEach(host::deleteAppWidgetId)
    }

    private companion object {
        const val HOST_ID = 1024
    }
}

/**
 * A widget's view, with a long press (and drag) for the launcher. The widget keeps its own
 * taps and scrolling; once the long press fires, the widget gets a cancel and the rest of the
 * touch goes to the launcher, so the widget doesn't also see a tap. Positions are in window
 * coordinates, which are also the home screen's root coordinates.
 */
class WidgetView(context: Context) : AppWidgetHostView(context) {
    var onLongPress: ((x: Float, y: Float) -> Unit)? = null
    var onLongPressMove: ((x: Float, y: Float) -> Unit)? = null
    /** The finger lifted ([cancelled] false), or the system took the touch away (true). */
    var onLongPressEnd: ((cancelled: Boolean) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var longPressed = false
    // The finger's last position on the screen. Screen positions stay right even while the
    // launcher moves this view around under the finger.
    private var lastRawX = 0f
    private var lastRawY = 0f
    private val windowOnScreen = IntArray(2)

    private fun inWindow(rawX: Float, rawY: Float, report: (Float, Float) -> Unit) {
        rootView.getLocationOnScreen(windowOnScreen)
        report(rawX - windowOnScreen[0], rawY - windowOnScreen[1])
    }

    private val longPressCheck = Runnable {
        longPressed = true
        // From here on the touch is the launcher's: don't let the list scroll (or open the
        // notification shade) as the finger drags the widget.
        parent?.requestDisallowInterceptTouchEvent(true)
        val now = SystemClock.uptimeMillis()
        val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
        onLongPress?.let { inWindow(lastRawX, lastRawY, it) }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        lastRawX = event.rawX
        lastRawY = event.rawY
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longPressed = false
                downX = event.x
                downY = event.y
                postDelayed(longPressCheck, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> when {
                longPressed -> onLongPressMove?.let { inWindow(event.rawX, event.rawY, it) }
                hypot(event.x - downX, event.y - downY) > touchSlop -> removeCallbacks(longPressCheck)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressCheck)
                if (longPressed) {
                    longPressed = false
                    onLongPressEnd?.invoke(event.actionMasked == MotionEvent.ACTION_CANCEL)
                    return true
                }
            }
        }
        if (longPressed) return true
        super.dispatchTouchEvent(event)
        // Keep receiving the touch even where the widget has nothing to tap, so the long press works there too.
        return true
    }
}
