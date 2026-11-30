package de.olidoh.relist.sync

import de.olidoh.relist.data.ListStore
import de.olidoh.relist.data.Merge
import de.olidoh.relist.data.RList
import de.olidoh.relist.data.RelistJson
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

class SharedListException(message: String) : IOException(message)

data class SyncResult(val uploaded: Int, val downloaded: Int, val lost: Int)

/**
 * Zwei-Wege-Abgleich mit OneDrive. Jede Liste ist eine Datei `<id>.json`: eigene Listen im App-Ordner
 * `OneDrive › Apps › re.list`, geteilte Listen dort, wo die andere Person sie abgelegt hat. Bei Änderungen auf beiden
 * Seiten werden die Fassungen je Eintrag zusammengeführt (siehe [Merge]); beim Hochladen schützt `If-Match`
 * davor, eine gleichzeitige Änderung zu überschreiben.
 */
class SyncEngine(
    private val store: ListStore,
    private val graph: GraphClient,
    private val meta: SyncMeta,
) {
    private val mutex = Mutex()
    private var uploaded = 0
    private var downloaded = 0

    suspend fun run(): SyncResult = mutex.withLock {
        uploaded = 0
        downloaded = 0
        var lost = 0
        val folder = graph.appFolder()
        val driveId = folder.driveId
        migrateLegacyFolder(driveId, folder.id)
        val remoteById = graph.children(driveId, folder.id)
            .filter { it.name.endsWith(".json") }
            .associateBy { it.name.removeSuffix(".json") }
        val links = meta.data.value.links.toMutableMap()

        // Eigene Listen
        val ownIds = (store.all.value.filter { links[it.id]?.own != false }.map { it.id } + remoteById.keys).distinct()
        for (id in ownIds) {
            val r = remoteById[id]
            if (r != null) {
                links[id] = syncFile(id, r.driveId.ifEmpty { driveId }, r.id, r.eTag, links[id], own = true) ?: continue
            } else {
                val local = store.raw(id) ?: continue
                if (local.deleted) {
                    // Nie hochgeladen oder in OneDrive schon entfernt: Markierung wird nicht mehr gebraucht
                    store.forget(id)
                    links.remove(id)
                    continue
                }
                val item = graph.uploadNew(driveId, folder.id, "$id.json", encode(local))
                uploaded++
                links[id] = Link(item.driveId.ifEmpty { driveId }, item.id, item.eTag, local.updatedAt, own = true)
            }
        }

        // Von anderen geteilte Listen
        for ((id, link) in links.filter { !it.value.own }) {
            val item = graph.item(link.driveId, link.itemId)
            if (item == null) {
                links[id] = link.copy(lost = true)
                lost++
                continue
            }
            val next = syncFile(id, link.driveId, link.itemId, item.eTag, link, own = false)
            val merged = store.raw(id)
            if (next == null || merged == null || merged.deleted) {
                // Die andere Person hat die Liste gelöscht
                store.forget(id)
                links.remove(id)
            } else {
                links[id] = next.copy(lost = false)
            }
        }

        meta.update { it.copy(links = links, lastSync = System.currentTimeMillis()) }
        SyncResult(uploaded, downloaded, lost)
    }

    /**
     * Holt Listen aus dem früheren Ordner `OneDrive › re.list` in den App-Ordner. Verschieben behält die Datei-ID,
     * deshalb funktionieren Freigaben für andere und die gespeicherten Verbindungen weiter. Liegt eine Liste schon
     * in beiden Ordnern (etwa weil ein Gerät mit alter Version sie neu angelegt hat), werden beide Fassungen
     * zusammengeführt. Der alte Ordner wird gelöscht, sobald er leer ist.
     */
    private suspend fun migrateLegacyFolder(driveId: String, folderId: String) {
        val legacy = graph.legacyFolder() ?: return
        if (legacy.id == folderId) return
        val legacyDrive = legacy.driveId.ifEmpty { driveId }
        val existing = graph.children(driveId, folderId).associateBy { it.name }
        for (file in graph.children(legacyDrive, legacy.id).filter { it.name.endsWith(".json") }) {
            val target = existing[file.name]
            if (target == null) {
                try {
                    graph.move(legacyDrive, file.id, folderId)
                    continue
                } catch (e: GraphException) {
                    // 409: gerade von einem anderen Gerät dorthin verschoben; unten zusammenführen
                    if (e.code != 409) throw e
                }
            }
            val current = target ?: graph.children(driveId, folderId).firstOrNull { it.name == file.name } ?: continue
            val old = graph.download(legacyDrive, file.id)?.let { decode(it) }
            val new = graph.download(driveId, current.id)?.let { decode(it) }
            if (old != null && new != null && old.id == new.id) {
                val merged = Merge.lists(new, old)
                if (merged != new) graph.upload(driveId, current.id, encode(merged), current.eTag)
            } else if (old != null && new == null) {
                graph.upload(driveId, current.id, encode(old), current.eTag)
            }
            graph.delete(legacyDrive, file.id)
        }
        if (graph.isEmpty(legacyDrive, legacy.id)) graph.delete(legacyDrive, legacy.id)
    }

    /** Gleicht eine Liste mit ihrer Datei ab und liefert die neue Verbindung (null: Datei unbrauchbar). */
    private suspend fun syncFile(id: String, driveId: String, itemId: String, eTag: String?, link: Link?, own: Boolean): Link? {
        var remoteETag = eTag
        repeat(3) {
            val local = store.raw(id)
            val localDirty = local != null && (link == null || local.updatedAt > link.syncedAt)
            if (local != null && link != null && link.eTag == remoteETag && !localDirty) return link

            val remote = graph.download(driveId, itemId)?.let { decode(it) }?.takeIf { it.id == id }
            if (remote == null) {
                // Datei leer oder beschädigt: mit dem Stand des Geräts überschreiben
                if (local == null) return null
                val item = graph.upload(driveId, itemId, encode(local), remoteETag)
                uploaded++
                return Link(driveId, itemId, item.eTag, local.updatedAt, own)
            }
            val merged = if (local == null) remote else Merge.lists(local, remote)
            var newETag = remoteETag
            if (merged != remote) {
                try {
                    newETag = graph.upload(driveId, itemId, encode(merged), remoteETag).eTag
                    uploaded++
                } catch (e: GraphException) {
                    if (e.code != 412) throw e
                    // Jemand hat die Datei gerade geändert: neu laden und noch einmal zusammenführen
                    remoteETag = graph.item(driveId, itemId)?.eTag
                    return@repeat
                }
            }
            if (merged != local) {
                store.applySynced(merged, local)
                downloaded++
            }
            return Link(driveId, itemId, newETag, merged.updatedAt, own)
        }
        throw IOException("Die Liste wird gerade von jemand anderem geändert. Bitte gleich noch einmal versuchen.")
    }

    /** Folgt einer von einer anderen Person geteilten Liste. Liefert die ID der Liste. */
    suspend fun addShared(url: String): String = mutex.withLock {
        val item = graph.resolveShare(url)
        if (!item.name.endsWith(".json")) throw SharedListException("Der Link führt nicht zu einer re.list-Liste.")
        val driveId = item.driveId
        val links = meta.data.value.links
        links.entries.firstOrNull { it.value.itemId == item.id }?.let {
            if (store.get(it.key) != null) return@withLock it.key
        }
        val remote = graph.download(driveId, item.id)?.let { decode(it) }
            ?: throw SharedListException("Die geteilte Datei ist keine re.list-Liste.")
        if (remote.deleted) throw SharedListException("Diese Liste wurde inzwischen gelöscht.")
        if (links[remote.id]?.own == true) throw SharedListException("Das ist deine eigene Liste.")
        store.applySynced(remote, store.raw(remote.id))
        meta.update {
            it.copy(links = it.links + (remote.id to Link(driveId, item.id, item.eTag, remote.updatedAt, own = false)))
        }
        remote.id
    }

    /** Erstellt einen Bearbeitungslink für eine bereits abgeglichene Liste. */
    suspend fun shareLink(listId: String): String {
        val link = meta.data.value.links[listId] ?: throw IOException("Die Liste ist noch nicht in OneDrive.")
        return graph.createEditLink(link.driveId, link.itemId)
    }

    private fun encode(list: RList): ByteArray = RelistJson.encodeToString(RList.serializer(), list).toByteArray()

    private fun decode(bytes: ByteArray): RList? =
        runCatching { RelistJson.decodeFromString(RList.serializer(), bytes.toString(Charsets.UTF_8)) }.getOrNull()
}
