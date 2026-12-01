package de.olidoh.relist.sync

import java.io.IOException

/** Eine Datei im App-Ordner eines Cloud-Speichers. [tag] ändert sich bei jeder Änderung der Datei. */
data class RemoteFile(val id: String, val name: String, val tag: String?)

/** Die Datei wurde seit dem letzten Abgleich von jemand anderem geändert. */
class CloudConflictException : IOException("Die Datei wurde gerade geändert")

/** Fehler eines Cloud-Speichers mit HTTP-Code. */
class CloudException(val code: Int, message: String) : IOException(message)

/**
 * Der App-Ordner `re.list` in einem Cloud-Speicher (Google Drive, Nextcloud, Synology). Jede Liste ist eine Datei
 * `<id>.json`. OneDrive läuft weiter über [GraphClient] und [SyncEngine], weil dort zusätzlich geteilt wird.
 */
interface CloudFolder {
    /** Alle Dateien im App-Ordner (legt ihn bei Bedarf an). */
    suspend fun list(): List<RemoteFile>

    /** Inhalt einer Datei oder null, wenn es sie nicht (mehr) gibt. */
    suspend fun download(file: RemoteFile): ByteArray?

    /** Legt eine neue Datei im App-Ordner an. */
    suspend fun create(name: String, bytes: ByteArray): RemoteFile

    /** Ersetzt den Inhalt, aber nur wenn die Datei noch den Stand [expectedTag] hat; sonst [CloudConflictException]. */
    suspend fun update(file: RemoteFile, bytes: ByteArray, expectedTag: String?): RemoteFile

    /** Aktueller Stand einer Datei oder null, wenn es sie nicht mehr gibt. */
    suspend fun stat(file: RemoteFile): RemoteFile?

    /** Angezeigter Kontoname. */
    suspend fun accountName(): String?
}
