package de.olidoh.relist.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import de.olidoh.relist.container
import de.olidoh.relist.data.setChecked
import de.olidoh.relist.sync.SyncWorker

/** Abhaken direkt im Widget: Eintrag wird erledigt und verschwindet aus dem Widget. */
class ToggleEntryAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val listId = parameters[ListWidget.KeyList] ?: return
        val sectionId = parameters[ListWidget.KeySection] ?: return
        val entryId = parameters[ListWidget.KeyEntry] ?: return
        context.container.store.update(listId) { it.setChecked(sectionId, entryId, true) }
        ListWidget().updateAll(context)
        // Auch dann hochladen, wenn die App gleich wieder beendet wird
        SyncWorker.enqueueOnce(context)
    }
}
