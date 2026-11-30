package de.olidoh.relist.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import de.olidoh.relist.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** „Widget hinzufügen“ aus der App: legt ein Widget für eine bestimmte Liste auf den Startbildschirm. */
object WidgetPin {
    /** false, wenn der Startbildschirm das nicht unterstützt. */
    fun request(context: Context, listId: String): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val callback = PendingIntent.getBroadcast(
            context,
            listId.hashCode(),
            Intent(context, WidgetPinReceiver::class.java)
                .setData(Uri.parse("relist://pin/$listId"))
                .putExtra(EXTRA_LIST_ID, listId),
            // Veränderbar, damit Android die ID des neuen Widgets anhängen kann
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return manager.requestPinAppWidget(ComponentName(context, ListWidgetReceiver::class.java), null, callback)
    }

    const val EXTRA_LIST_ID = "listId"
}

/** Wird aufgerufen, sobald das Widget auf dem Startbildschirm liegt, und verbindet es mit der Liste. */
class WidgetPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val listId = intent.getStringExtra(WidgetPin.EXTRA_LIST_ID) ?: return
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        context.container.widgets.set(appWidgetId, listId)
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ListWidget().updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}

/** Alle Widgets neu zeichnen (z. B. nach einer Änderung oder Synchronisierung). */
suspend fun refreshWidgets(context: Context) {
    if (GlanceAppWidgetManager(context).getGlanceIds(ListWidget::class.java).isNotEmpty()) {
        ListWidget().updateAll(context)
    }
}
