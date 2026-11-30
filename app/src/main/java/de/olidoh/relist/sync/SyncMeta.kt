package de.olidoh.relist.sync

import android.content.Context
import de.olidoh.relist.data.RelistJson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.io.File

/** Verbindung einer Liste mit ihrer Datei in OneDrive. */
@Serializable
data class Link(
    val driveId: String,
    val itemId: String,
    /** Stand der Datei beim letzten Abgleich. */
    val eTag: String? = null,
    /** `updatedAt` der Liste beim letzten Abgleich; spätere lokale Änderungen müssen hochgeladen werden. */
    val syncedAt: Long = 0,
    /** true: liegt im eigenen App-Ordner „Apps › re.list“; false: von einer anderen Person geteilt. */
    val own: Boolean = true,
    /** Die geteilte Datei ist nicht mehr erreichbar (gelöscht oder Freigabe entzogen). */
    val lost: Boolean = false,
)

@Serializable
data class SyncMetaData(
    val links: Map<String, Link> = emptyMap(),
    val lastSync: Long = 0,
    val account: String? = null,
)

/** Speichert die OneDrive-Verbindungen der Listen in `files/sync.json`. */
class SyncMeta(context: Context) {
    private val file = File(context.filesDir, "sync.json")
    private val _data = MutableStateFlow(load())
    val data: StateFlow<SyncMetaData> = _data.asStateFlow()

    @Synchronized
    fun update(change: (SyncMetaData) -> SyncMetaData) {
        val next = change(_data.value)
        if (next == _data.value) return
        _data.value = next
        val tmp = File(file.path + ".tmp")
        tmp.writeText(RelistJson.encodeToString(SyncMetaData.serializer(), next))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private fun load(): SyncMetaData = runCatching {
        RelistJson.decodeFromString(SyncMetaData.serializer(), file.readText())
    }.getOrDefault(SyncMetaData())
}
