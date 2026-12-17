package de.olidoh.relist.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import de.olidoh.relist.MainActivity
import de.olidoh.relist.container
import de.olidoh.relist.data.ListType
import de.olidoh.relist.data.RList
import de.olidoh.relist.ui.BrandRed
import de.olidoh.relist.ui.postItInk
import de.olidoh.relist.ui.postItColor

/**
 * Widget für eine Liste. Einkaufslisten zeigen die offenen Einträge je Rubrik zum direkten Abhaken,
 * Notizzettel ihren Text. Tippen auf den Titel öffnet genau diese Liste in der App.
 * Ist der Inhalt länger als das Widget, lässt er sich vertikal scrollen.
 */
class ListWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val c = context.container
        provideContent {
            val lists by c.store.all.collectAsState()
            val mapping by c.widgets.map.collectAsState()
            val listId = mapping[appWidgetId]
            val list = listId?.let { lid -> lists.firstOrNull { it.id == lid && !it.deleted } }
            if (list == null) {
                Unassigned(context, appWidgetId, deleted = listId != null)
            } else {
                when (list.type) {
                    ListType.SHOPPING -> ShoppingWidget(context, list)
                    ListType.NOTE -> NoteWidget(context, list)
                }
            }
        }
    }

    companion object {
        val KeyList = ActionParameters.Key<String>("listId")
        val KeySection = ActionParameters.Key<String>("sectionId")
        val KeyEntry = ActionParameters.Key<String>("entryId")

        private val Surface = ColorProvider(day = Color(0xFFFFF8F7), night = Color(0xFF231918))
        private val OnSurface = ColorProvider(day = Color(0xFF231918), night = Color(0xFFF1DEDC))
        private val Muted = ColorProvider(day = Color(0xFF857371), night = Color(0xFFA08C8A))
        private val Accent = ColorProvider(day = Color(0xFF960019), night = Color(0xFFFFB3AD))
        private val White = ColorProvider(day = Color.White, night = Color.White)
        private val Brand = ColorProvider(day = BrandRed, night = BrandRed)

        /** Öffnet die App direkt bei dieser Liste. Die Daten-URI macht den Intent je Liste eindeutig. */
        fun openListIntent(context: Context, listId: String): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse("relist://list/$listId"))
                .putExtra(MainActivity.EXTRA_LIST_ID, listId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        fun configureIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetConfigActivity::class.java)
                .setData(Uri.parse("relist://widget/$appWidgetId"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    @Composable
    private fun Header(context: Context, list: RList, subtitle: String?) {
        Row(
            GlanceModifier.fillMaxWidth().background(Brand).padding(horizontal = 12.dp, vertical = 8.dp)
                .clickable(actionStartActivity(openListIntent(context, list.id))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                list.name,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = White, fontWeight = FontWeight.Bold, fontSize = 15.sp),
                maxLines = 1,
            )
            if (subtitle != null) Text(subtitle, style = TextStyle(color = White, fontSize = 13.sp))
        }
    }

    @Composable
    private fun ShoppingWidget(context: Context, list: RList) {
        val open = list.openCount
        Column(GlanceModifier.fillMaxSize().background(Surface).cornerRadius(16.dp)) {
            Header(context, list, if (open > 0) "$open offen" else null)
            if (open == 0) {
                Box(
                    GlanceModifier.fillMaxSize().padding(12.dp).clickable(actionStartActivity(openListIntent(context, list.id))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Alles erledigt ✓", style = TextStyle(color = Muted, fontSize = 14.sp))
                }
                return@Column
            }
            val showHeaders = list.sections.size > 1 || list.sections.any { it.name.isNotBlank() }
            // defaultWeight statt fillMaxSize: Die Liste bekommt genau den Platz unter der Kopfzeile. Sonst ragt
            // sie unten über das Widget hinaus und die letzten Einträge sind auch beim Scrollen nicht erreichbar.
            LazyColumn(GlanceModifier.defaultWeight().fillMaxWidth().padding(horizontal = 4.dp)) {
                list.sections.forEach { section ->
                    val entries = section.open
                    if (entries.isEmpty()) return@forEach
                    if (showHeaders) {
                        item {
                            Text(
                                section.name.ifBlank { "Ohne Rubrik" },
                                modifier = GlanceModifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 2.dp),
                                style = TextStyle(color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                maxLines = 1,
                            )
                        }
                    }
                    items(entries) { entry ->
                        CheckBox(
                            checked = false,
                            onCheckedChange = actionRunCallback<ToggleEntryAction>(
                                actionParametersOf(KeyList to list.id, KeySection to section.id, KeyEntry to entry.id),
                            ),
                            text = entry.text,
                            style = TextStyle(color = OnSurface, fontSize = 14.sp),
                            modifier = GlanceModifier.fillMaxWidth(),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun NoteWidget(context: Context, list: RList) {
        val paper = postItColor(list.color)
        val open = actionStartActivity(openListIntent(context, list.id))
        // Der Text steht zeilenweise in einer LazyColumn, damit lange Notizen mit dem Finger
        // gescrollt werden können. Kurz tippen öffnet weiterhin die Notiz in der App.
        val lines = list.note.ifBlank { "Leer" }.trimEnd().split('\n')
        Column(
            GlanceModifier.fillMaxSize().background(ColorProvider(day = paper, night = paper)).cornerRadius(16.dp)
                .padding(12.dp).clickable(open),
        ) {
            val ink = postItInk(paper).let { ColorProvider(day = it, night = it) }
            Text(
                list.name,
                modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp).clickable(open),
                style = TextStyle(color = ink, fontWeight = FontWeight.Bold, fontSize = 15.sp),
                maxLines = 1,
            )
            LazyColumn(GlanceModifier.defaultWeight().fillMaxWidth()) {
                items(lines) { line ->
                    Text(
                        // Leere Zeilen als Leerzeichen, damit Absätze ihre Höhe behalten
                        line.ifEmpty { " " },
                        modifier = GlanceModifier.fillMaxWidth().clickable(open),
                        style = TextStyle(color = ink, fontSize = 14.sp),
                    )
                }
            }
        }
    }

    @Composable
    private fun Unassigned(context: Context, appWidgetId: Int, deleted: Boolean) {
        Box(
            GlanceModifier.fillMaxSize().background(Surface).cornerRadius(16.dp).padding(16.dp)
                .clickable(actionStartActivity(configureIntent(context, appWidgetId))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (deleted) "Die Liste wurde gelöscht. Tippen, um eine andere zu wählen."
                else "Tippen, um eine Liste für dieses Widget zu wählen.",
                style = TextStyle(color = OnSurface, fontSize = 14.sp),
            )
        }
    }
}
