package de.olidoh.relist.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

/**
 * Speichert jede Liste als eigene JSON-Datei unter `files/lists/<id>.json`. Alle Listen liegen zusätzlich im
 * Speicher; geschrieben wird nacheinander im Hintergrund.
 */
class ListStore(context: Context) {
    private val dir = File(context.filesDir, "lists").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Executors.newSingleThreadExecutor().asCoroutineDispatcher())
    private val _all = MutableStateFlow(load())

    /** Alle Listen, auch die als gelöscht markierten (für die Synchronisierung). */
    val all: StateFlow<List<RList>> = _all.asStateFlow()

    fun get(id: String): RList? = _all.value.firstOrNull { it.id == id && !it.deleted }

    /** Wird nach jeder lokalen Änderung aufgerufen (startet die Synchronisierung). */
    var onLocalChange: (() -> Unit)? = null

    /** Legt eine Liste an oder ersetzt sie (lokale Änderung). */
    fun put(list: RList) {
        // Immer später als der bisherige Stand, auch wenn ein anderes Gerät eine vorgehende Uhr hat
        val before = raw(list.id)?.updatedAt ?: 0
        save(list.copy(updatedAt = maxOf(now(), before + 1, list.updatedAt + 1)))
        onLocalChange?.invoke()
    }

    /** Übernimmt den Stand aus der Synchronisierung, ohne ihn als neue lokale Änderung zu zählen. */
    fun putSynced(list: RList) = save(list)

    /**
     * Übernimmt das Ergebnis eines Abgleichs. Hat sich die Liste währenddessen auf dem Gerät geändert ([base] ist
     * nicht mehr der aktuelle Stand), werden beide Fassungen zusammengeführt, damit keine Eingabe verloren geht.
     */
    fun applySynced(merged: RList, base: RList?) {
        var result = merged
        _all.update { cur ->
            val current = cur.firstOrNull { it.id == merged.id }
            result = if (current == null || current == base) merged else Merge.lists(current, merged)
            cur.filterNot { it.id == merged.id } + result
        }
        val toWrite = result
        scope.launch { write(toWrite) }
    }

    /** Liste auch dann, wenn sie als gelöscht markiert ist. */
    fun raw(id: String): RList? = _all.value.firstOrNull { it.id == id }

    /** Entfernt eine Liste ganz vom Gerät, ohne Löschmarkierung (z. B. geteilte Liste nicht mehr folgen). */
    fun forget(id: String) {
        _all.update { cur -> cur.filterNot { it.id == id } }
        scope.launch { File(dir, "$id.json").delete() }
    }

    private fun save(list: RList) {
        _all.update { cur -> cur.filterNot { it.id == list.id } + list }
        scope.launch { write(list) }
    }

    /** Ändert eine vorhandene Liste. Ohne Wirkung, wenn es sie nicht (mehr) gibt oder nichts geändert wurde. */
    fun update(id: String, change: (RList) -> RList) {
        val cur = get(id) ?: return
        val next = change(cur)
        if (next != cur) put(next)
    }

    /** Markiert eine Liste als gelöscht und leert ihren Inhalt. */
    fun delete(id: String) = update(id) { it.markDeleted() }

    private fun load(): List<RList> =
        dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { f ->
            runCatching { RelistJson.decodeFromString(RList.serializer(), f.readText()) }.getOrNull()
        }

    private fun write(list: RList) {
        val target = File(dir, "${list.id}.json")
        val tmp = File(dir, "${list.id}.json.tmp")
        tmp.writeText(RelistJson.encodeToString(RList.serializer(), list))
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }
}
