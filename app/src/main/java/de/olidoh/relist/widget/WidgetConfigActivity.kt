package de.olidoh.relist.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import de.olidoh.relist.container
import de.olidoh.relist.data.ListType
import de.olidoh.relist.ui.RelistTheme
import de.olidoh.relist.ui.RelistTopBar
import kotlinx.coroutines.launch

/** Auswahl der Liste, die ein Widget zeigen soll (beim Anlegen und über „Widget anpassen“). */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Abbrechen entfernt ein gerade neu gezogenes Widget wieder
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        enableEdgeToEdge()
        val store = container.store
        setContent {
            RelistTheme {
                val all by store.all.collectAsStateWithLifecycle()
                val lists = all.filter { !it.deleted }.sortedBy { it.position }
                Scaffold(topBar = { RelistTopBar(title = { Text("Liste fürs Widget wählen") }) }) { padding ->
                    if (lists.isEmpty()) {
                        Text(
                            "Noch keine Listen. Lege zuerst in re.list eine Liste an.",
                            Modifier.padding(padding).padding(24.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                            items(lists, key = { it.id }) { list ->
                                ListItem(
                                    headlineContent = { Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = {
                                        Text(if (list.type == ListType.SHOPPING) "Einkaufsliste · ${list.openCount} offen" else "Notizzettel")
                                    },
                                    leadingContent = {
                                        Icon(
                                            if (list.type == ListType.SHOPPING) Icons.Outlined.ShoppingCart else Icons.AutoMirrored.Outlined.StickyNote2,
                                            contentDescription = null,
                                        )
                                    },
                                    modifier = Modifier.clickable { choose(appWidgetId, list.id) },
                                )
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun choose(appWidgetId: Int, listId: String) {
        container.widgets.set(appWidgetId, listId)
        lifecycleScope.launch {
            refreshWidgets(this@WidgetConfigActivity)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
            finish()
        }
    }
}
