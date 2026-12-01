package de.olidoh.relist.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

/** Art einer Liste. */
@Serializable
enum class ListType {
    /** Einkaufsliste mit Rubriken und abhakbaren Einträgen. */
    SHOPPING,

    /** Notizzettel wie ein Post-it mit freiem Text. */
    NOTE,
}

/** Ein Punkt einer Einkaufsliste. */
@Serializable
data class Entry(
    val id: String = newId(),
    val text: String,
    val checked: Boolean = false,
    /** Zeitpunkt des Abhakens; bestimmt die Reihenfolge der erledigten Einträge. */
    val checkedAt: Long = 0,
    val updatedAt: Long = now(),
)

/** Rubrik einer Einkaufsliste, z. B. „Einkaufen bei A“. Eine Rubrik ohne Namen ist die Standard-Rubrik. */
@Serializable
data class Section(
    val id: String = newId(),
    val name: String = "",
    /** Gespeicherte Reihenfolge. Angezeigt werden erst die offenen, dann die erledigten Einträge. */
    val entries: List<Entry> = emptyList(),
    /** Letzte Änderung des Namens. Einträge tragen ihre eigene Zeit. */
    val updatedAt: Long = now(),
) {
    /** Offene Einträge in ihrer Reihenfolge. */
    val open: List<Entry> get() = entries.filter { !it.checked }

    /** Erledigte Einträge, zuletzt abgehakt ganz unten. */
    val done: List<Entry> get() = entries.filter { it.checked }.sortedBy { it.checkedAt }
}

/** Eine Liste. Jede Liste liegt in einer eigenen Datei (später auch auf OneDrive). */
@Serializable
data class RList(
    val id: String = newId(),
    val name: String,
    val type: ListType,
    val sections: List<Section> = if (type == ListType.SHOPPING) listOf(Section()) else emptyList(),
    /** Text des Notizzettels. */
    val note: String = "",
    /** Farbe des Notizzettels: Index in die Post-it-Farben oder eigene Farbe als 0xFFRRGGBB (siehe postItColor). */
    val color: Int = 0,
    /** Reihenfolge auf der Startseite. */
    val position: Long = now(),
    val createdAt: Long = now(),
    /** Letzte lokale Änderung irgendeiner Art (für die Synchronisierung). */
    val updatedAt: Long = now(),
    /** Gelöscht; bleibt als Markierung erhalten, damit die Löschung synchronisiert wird. */
    val deleted: Boolean = false,
    /** Letzte Änderung von Name, Farbe, Platz oder Löschung. */
    val metaUpdatedAt: Long = createdAt,
    /** Letzte Änderung des Notiztextes. */
    val noteUpdatedAt: Long = createdAt,
    /** Letzte Änderung der Reihenfolge der Rubriken. */
    val orderUpdatedAt: Long = createdAt,
    /** Gelöschte Rubriken (ID → Zeitpunkt), damit sie beim Zusammenführen nicht zurückkommen. */
    val deletedSections: Map<String, Long> = emptyMap(),
    /** Gelöschte Einträge (ID → Zeitpunkt). */
    val deletedEntries: Map<String, Long> = emptyMap(),
) {
    val openCount: Int get() = sections.sumOf { s -> s.entries.count { !it.checked } }
    val doneCount: Int get() = sections.sumOf { s -> s.entries.count { it.checked } }
}

fun newId(): String = UUID.randomUUID().toString()

fun now(): Long = System.currentTimeMillis()

val RelistJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
