package de.olidoh.relist.widget

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Welche Liste in welchem Widget angezeigt wird (App-Widget-ID → Listen-ID). */
class WidgetPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    private val _map = MutableStateFlow(load())
    val map: StateFlow<Map<Int, String>> = _map.asStateFlow()

    fun listFor(appWidgetId: Int): String? = _map.value[appWidgetId]

    @Synchronized
    fun set(appWidgetId: Int, listId: String) {
        prefs.edit().putString(key(appWidgetId), listId).apply()
        _map.value = _map.value + (appWidgetId to listId)
    }

    @Synchronized
    fun remove(appWidgetIds: IntArray) {
        prefs.edit().apply { appWidgetIds.forEach { remove(key(it)) } }.apply()
        _map.value = _map.value - appWidgetIds.toSet()
    }

    private fun load(): Map<Int, String> = prefs.all.mapNotNull { (k, v) ->
        val id = k.removePrefix(PREFIX).toIntOrNull()
        if (k.startsWith(PREFIX) && id != null && v is String) id to v else null
    }.toMap()

    private fun key(appWidgetId: Int) = "$PREFIX$appWidgetId"

    companion object {
        private const val PREFIX = "list_"
    }
}
