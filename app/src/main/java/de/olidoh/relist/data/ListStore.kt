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

    /** Legt eine Liste an oder ersetzt sie. */
    fun put(list: RList) {
        val stamped = list.copy(updatedAt = now())
        _all.update { cur -> cur.filterNot { it.id == stamped.id } + stamped }
        scope.launch { write(stamped) }
    }

    /** Ändert eine vorhandene Liste. Ohne Wirkung, wenn es sie nicht (mehr) gibt oder nichts geändert wurde. */
    fun update(id: String, change: (RList) -> RList) {
        val cur = get(id) ?: return
        val next = change(cur)
        if (next != cur) put(next)
    }

    /** Markiert eine Liste als gelöscht und leert ihren Inhalt. */
    fun delete(id: String) = update(id) { it.copy(deleted = true, sections = emptyList(), note = "") }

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
