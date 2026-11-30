package de.olidoh.relist.sync

import android.content.Intent
import de.olidoh.relist.data.ListStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SyncState {
    data object Idle : SyncState
    data object Running : SyncState
    data class Done(val time: Long) : SyncState
    data class Failed(val message: String) : SyncState
}

/**
 * Steuert die Synchronisierung für die ganze App: kurz nach jeder Änderung, beim Öffnen der App und auf Knopfdruck.
 * Mehrere Änderungen kurz hintereinander werden zu einem Abgleich zusammengefasst.
 */
class SyncManager(
    private val scope: CoroutineScope,
    private val store: ListStore,
    val auth: AuthManager,
    private val graph: GraphClient,
    val meta: SyncMeta,
) {
    private val engine = SyncEngine(store, graph, meta)
    private var pending: Job? = null
    private var running: Job? = null
    private var again = false

    private val _state = MutableStateFlow<SyncState>(
        meta.data.value.lastSync.takeIf { it > 0 }?.let { SyncState.Done(it) } ?: SyncState.Idle,
    )
    val state: StateFlow<SyncState> = _state.asStateFlow()

    /** Meldungen für die Oberfläche (z. B. Fehler beim manuellen Abgleich). */
    var onMessage: ((String) -> Unit)? = null

    val signedIn: StateFlow<Boolean> get() = auth.signedIn

    init {
        store.onLocalChange = { requestSync(CHANGE_DELAY_MS) }
    }

    fun requestSync(delayMs: Long = 0, manual: Boolean = false) {
        if (!auth.signedIn.value) {
            if (manual) onMessage?.invoke("Bitte zuerst in den Einstellungen mit OneDrive verbinden.")
            return
        }
        pending?.cancel()
        pending = scope.launch {
            if (delayMs > 0) delay(delayMs)
            if (running?.isActive == true) {
                again = true
                return@launch
            }
            running = scope.launch { runLoop(manual) }
        }
    }

    private suspend fun runLoop(manual: Boolean) {
        _state.value = SyncState.Running
        try {
            do {
                again = false
                val result = engine.run()
                if (manual) {
                    onMessage?.invoke(
                        if (result.lost > 0) "Synchronisiert. ${result.lost} geteilte Liste(n) sind nicht mehr erreichbar."
                        else "Synchronisiert.",
                    )
                }
            } while (again)
            _state.value = SyncState.Done(System.currentTimeMillis())
        } catch (e: NotSignedInException) {
            _state.value = SyncState.Failed("OneDrive-Anmeldung abgelaufen. Bitte in den Einstellungen neu verbinden.")
            onMessage?.invoke("OneDrive-Anmeldung abgelaufen. Bitte in den Einstellungen neu verbinden.")
        } catch (e: Exception) {
            val text = "Synchronisierung fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}"
            _state.value = SyncState.Failed(text)
            if (manual) onMessage?.invoke(text)
        }
    }

    /** Abgleich ohne Verzögerung, z. B. aus dem Hintergrund. Liefert false bei einem Fehler. */
    suspend fun syncNow(): Boolean {
        if (!auth.signedIn.value) return true
        return try {
            engine.run()
            _state.value = SyncState.Done(System.currentTimeMillis())
            true
        } catch (e: Exception) {
            _state.value = SyncState.Failed("Synchronisierung fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}")
            false
        }
    }

    fun signInIntent(): Intent = auth.buildSignInIntent()

    suspend fun onSignInResult(data: Intent?): Result<Unit> {
        val result = auth.handleSignInResult(data)
        if (result.isSuccess) {
            val name = graph.accountName()
            meta.update { it.copy(account = name) }
            requestSync(manual = true)
        }
        return result
    }

    /** Abmelden. Die Listen bleiben auf dem Gerät; die Verbindungen zu OneDrive werden vergessen. */
    fun signOut() {
        pending?.cancel()
        running?.cancel()
        auth.signOut()
        meta.update { SyncMetaData() }
        _state.value = SyncState.Idle
    }

    /** Folgt einer geteilten Liste über ihren Freigabelink. */
    suspend fun addShared(url: String): String {
        if (!auth.signedIn.value) throw SharedListException("Bitte zuerst in den Einstellungen mit OneDrive verbinden.")
        return engine.addShared(url)
    }

    /** Lädt die Liste falls nötig hoch und erstellt einen Bearbeitungslink. */
    suspend fun shareLink(listId: String): String {
        if (!auth.signedIn.value) throw SharedListException("Zum Teilen bitte zuerst in den Einstellungen mit OneDrive verbinden.")
        if (meta.data.value.links[listId] == null) {
            running?.join()
            engine.run()
        }
        return engine.shareLink(listId)
    }

    /** Einer geteilten Liste nicht mehr folgen: nur auf diesem Gerät entfernen, bei den anderen bleibt sie. */
    fun unfollow(listId: String) {
        meta.update { it.copy(links = it.links - listId) }
        store.forget(listId)
    }

    fun isShared(listId: String): Boolean = meta.data.value.links[listId]?.own == false

    companion object {
        private const val CHANGE_DELAY_MS = 3000L
    }
}
