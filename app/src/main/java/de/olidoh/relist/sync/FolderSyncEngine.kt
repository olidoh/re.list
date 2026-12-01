package de.olidoh.relist.sync

import de.olidoh.relist.data.ListStore
import de.olidoh.relist.data.Merge
import de.olidoh.relist.data.RList
import de.olidoh.relist.data.RelistJson
import java.io.IOException

/**
 * Zwei-Wege-Abgleich mit dem App-Ordner `re.list` in Google Drive, Nextcloud oder auf einer Synology. Funktioniert
 * wie [SyncEngine] für OneDrive (Datei `<id>.json` je Liste, Zusammenführen je Eintrag über [Merge], Schutz vor
 * gleichzeitigen Änderungen), nur ohne geteilte Listen.
 */
class FolderSyncEngine(
    private val store: ListStore,
    private val folder: CloudFolder,
    private val meta: SyncMeta,
) {
    private var uploaded = 0
    private var downloaded = 0

    suspend fun run(): SyncResult {
        uploaded = 0
        downloaded = 0
        val remoteById = folder.list()
            .filter { it.name.endsWith(".json") }
            .associateBy { it.name.removeSuffix(".json") }
        val links = meta.data.value.links.toMutableMap()

        val ids = (store.all.value.map { it.id } + remoteById.keys).distinct()
        for (id in ids) {
            val remote = remoteById[id]
            if (remote != null) {
                val next = syncFile(id, remote, links[id])
                if (next == null) links.remove(id) else links[id] = next
            } else {
                val local = store.raw(id) ?: continue
                if (local.deleted) {
                    // Nie hochgeladen oder in der Cloud schon entfernt: Markierung wird nicht mehr gebraucht
                    store.forget(id)
                    links.remove(id)
                    continue
                }
                val file = folder.create("$id.json", encode(local))
                uploaded++
                links[id] = Link("", file.id, file.tag, local.updatedAt, own = true)
            }
        }
        meta.update { it.copy(links = links, lastSync = System.currentTimeMillis()) }
        return SyncResult(uploaded, downloaded, 0)
    }

    private suspend fun syncFile(id: String, file: RemoteFile, link: Link?): Link? {
        var current = file
        repeat(3) {
            val local = store.raw(id)
            val localDirty = local != null && (link == null || local.updatedAt > link.syncedAt)
            if (local != null && link != null && link.eTag != null && link.eTag == current.tag && !localDirty) {
                return link.copy(itemId = current.id)
            }

            val remote = folder.download(current)?.let { decode(it) }?.takeIf { it.id == id }
            if (remote == null) {
                // Datei leer oder beschädigt: mit dem Stand des Geräts überschreiben
                if (local == null) return null
                val saved = folder.update(current, encode(local), null)
                uploaded++
                return Link("", saved.id, saved.tag, local.updatedAt, own = true)
            }
            val merged = if (local == null) remote else Merge.lists(local, remote)
            var tag = current.tag
            if (merged != remote) {
                try {
                    tag = folder.update(current, encode(merged), current.tag).tag
                    uploaded++
                } catch (e: CloudConflictException) {
                    // Ein anderes Gerät hat die Datei gerade geändert: neu laden und noch einmal zusammenführen
                    current = folder.stat(current) ?: return null
                    return@repeat
                }
            }
            if (merged != local) {
                store.applySynced(merged, local)
                downloaded++
            }
            return Link("", current.id, tag, merged.updatedAt, own = true)
        }
        throw IOException("Die Liste wird gerade auf einem anderen Gerät geändert. Bitte gleich noch einmal versuchen.")
    }

    private fun encode(list: RList): ByteArray = RelistJson.encodeToString(RList.serializer(), list).toByteArray()

    private fun decode(bytes: ByteArray): RList? =
        runCatching { RelistJson.decodeFromString(RList.serializer(), bytes.toString(Charsets.UTF_8)) }.getOrNull()
}
