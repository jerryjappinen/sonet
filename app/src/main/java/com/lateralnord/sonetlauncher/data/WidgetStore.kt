package com.lateralnord.sonetlauncher.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * A widget on the home screen: its system widget id and where in the list it sits. Widgets
 * in the same [slot] are shown in the order they're stored. [height] is in dp, if the user
 * resized it; otherwise the widget's own default applies. Likewise [width], in dp; if not set,
 * the widget is full width.
 */
data class PlacedWidget(
    val id: Int,
    val slot: String,
    val height: Float? = null,
    val width: Float? = null,
)

/**
 * Places a widget can sit: above the first app, between two sections (above the divider of
 * the lower one), or at the very end of the list.
 */
object WidgetSlot {
    const val TOP = "top"
    const val BOTTOM = "bottom"
    fun beforeDivider(dividerId: String) = "before:$dividerId"
}

/** Persists the home screen's widgets, in order. */
class WidgetStore(context: Context) {
    private val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    private val _widgets = MutableStateFlow(read())
    val widgets: StateFlow<List<PlacedWidget>> = _widgets.asStateFlow()

    fun save(widgets: List<PlacedWidget>) {
        prefs.edit { putString(KEY, write(widgets)) }
        _widgets.value = widgets
    }

    private fun read(): List<PlacedWidget> = runCatching {
        val array = JSONArray(prefs.getString(KEY, "[]"))
        List(array.length()) { i ->
            val obj = array.getJSONObject(i)
            PlacedWidget(
                id = obj.getInt("id"),
                slot = obj.getString("slot"),
                height = if (obj.has("height")) obj.getDouble("height").toFloat() else null,
                width = if (obj.has("width")) obj.getDouble("width").toFloat() else null,
            )
        }
    }.getOrDefault(emptyList())

    private fun write(widgets: List<PlacedWidget>): String = JSONArray().apply {
        widgets.forEach { widget ->
            put(JSONObject().apply {
                put("id", widget.id)
                put("slot", widget.slot)
                widget.height?.let { put("height", it.toDouble()) }
                widget.width?.let { put("width", it.toDouble()) }
            })
        }
    }.toString()

    private companion object {
        const val KEY = "widgets"
    }
}
