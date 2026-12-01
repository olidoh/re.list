package de.olidoh.relist.sync

import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationResult
import de.olidoh.relist.data.ListStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

sealed interface SyncState {
    data object Idle : SyncState
    data object Running : SyncState
    data class Done(val time: Long) : SyncState
    data class Failed(val message: String) : SyncState
}

/**
 * Steuert die Synchronisierung für die ganze App: kurz nach jeder Änderung, beim Öffnen der App und auf Knopfdruck.
 * Mehrere Änderungen kurz hintereinander werden zu einem Abgleich zusammengefasst. Ziel ist OneDrive (mit geteilten
 * Listen) oder einer der Speicher Google Drive, Nextcloud, Synology NAS ([Provider]).
 */
class SyncManager(
    private val scope: CoroutineScope,
    private val store: ListStore,
    val auth: AuthManager,
    private val graph: GraphClient,
    val meta: SyncMeta,
    val accounts: CloudAccounts,
    private val google: GoogleAuth,
    private val http: OkHttpClient,
) {
    private val engine = SyncEngine(store, graph, meta)
    private val folderMutex = Mutex()
    private var folderEngine: Pair<Provider, FolderSyncEngine>? = null
    private var pending: Job? = null
    private var running: Job? = null
    private var again = false

    private val _state = MutableStateFlow<SyncState>(
        meta.data.value.lastSync.takeIf { it > 0 }?.let { SyncState.Done(it) } ?: SyncState.Idle,
    )
    val state: StateFlow<SyncState> = _state.asStateFlow()

    /** Meldungen für die Oberfläche (z. B. Fehler beim manuellen Abgleich). */
    var onMessage: ((String) -> Unit)? = null

    /** Gewähltes Sync-Ziel oder null. */
    val provider: StateFlow<Provider?> get() = accounts.provider

    /** Mit einem Sync-Ziel verbunden (bei OneDrive: angemeldet). */
    val signedIn: StateFlow<Boolean> = combine(auth.signedIn, accounts.provider) { ms, p -> isConnected(ms, p) }
        .stateIn(scope, SharingStarted.Eagerly, isConnected(auth.signedIn.value, accounts.provider.value))

    private fun isConnected(microsoft: Boolean, p: Provider?) = if (p == Provider.ONEDRIVE) microsoft else p != null

    fun connectedNow() = isConnected(auth.signedIn.value, accounts.provider.value)

    private val label: String get() = accounts.provider.value?.label ?: "Cloud"

    init {
        store.onLocalChange = { requestSync(CHANGE_DELAY_MS) }
    }

    fun requestSync(delayMs: Long = 0, manual: Boolean = false) {
        if (!connectedNow()) {
            if (manual) onMessage?.invoke("Bitte zuerst in den Einstellungen ein Sync-Ziel verbinden.")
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
                val result = runEngine()
                if (manual) {
                    onMessage?.invoke(
                        if (result.lost > 0) "Synchronisiert. ${result.lost} geteilte Liste(n) sind nicht mehr erreichbar."
                        else "Synchronisiert.",
                    )
                }
            } while (again)
            _state.value = SyncState.Done(System.currentTimeMillis())
        } catch (e: CancellationException) {
            throw e
        } catch (e: NotSignedInException) {
            val text = "$label-Anmeldung abgelaufen. Bitte in den Einstellungen neu verbinden."
            _state.value = SyncState.Failed(text)
            onMessage?.invoke(text)
        } catch (e: Exception) {
            val text = "Synchronisierung fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}"
            _state.value = SyncState.Failed(text)
            if (manual) onMessage?.invoke(text)
        }
    }

    /** Abgleich ohne Verzögerung, z. B. aus dem Hintergrund. Liefert false bei einem Fehler. */
    suspend fun syncNow(): Boolean {
        if (!connectedNow()) return true
        return try {
            runEngine()
            _state.value = SyncState.Done(System.currentTimeMillis())
            true
        } catch (e: Exception) {
            _state.value = SyncState.Failed("Synchronisierung fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}")
            false
        }
    }

    /** Ein Abgleich mit dem gewählten Ziel. */
    private suspend fun runEngine(): SyncResult = when (val p = accounts.provider.value) {
        null -> SyncResult(0, 0, 0)
        Provider.ONEDRIVE -> engine.run()
        else -> folderMutex.withLock { folderEngineFor(p).run() }
    }

    private fun folderEngineFor(p: Provider): FolderSyncEngine {
        folderEngine?.takeIf { it.first == p }?.let { return it.second }
        val folder: CloudFolder = when (p) {
            Provider.GOOGLE_DRIVE -> GoogleDriveClient(http, google)
            Provider.NEXTCLOUD, Provider.SYNOLOGY -> {
                val acc = accounts.webDav() ?: throw NotSignedInException()
                val base = acc.baseUrl.toHttpUrlOrNull() ?: throw NotSignedInException()
                WebDavClient(http, base, acc.user, acc.password, p.label)
            }
            Provider.ONEDRIVE -> error("OneDrive läuft über SyncEngine")
        }
        return FolderSyncEngine(store, folder, meta).also { folderEngine = p to it }
    }

    /**
     * Wechselt das Ziel. Die Listen bleiben auf dem Gerät; die Verbindungen zum bisherigen Ziel werden vergessen,
     * beim nächsten Abgleich landen alle Listen im neuen Ziel.
     */
    private fun switchTo(p: Provider?, account: String?) {
        pending?.cancel()
        running?.cancel()
        val before = accounts.provider.value
        if (before == Provider.ONEDRIVE && p != Provider.ONEDRIVE) auth.signOut()
        if (before == Provider.GOOGLE_DRIVE) google.forget()
        folderEngine = null
        if (before != p) {
            meta.update { SyncMetaData(account = account) }
        } else {
            meta.update { it.copy(account = account) }
        }
        accounts.setProvider(p)
        _state.value = SyncState.Idle
    }

    // ---------------- OneDrive ----------------

    fun signInIntent(): Intent = auth.buildSignInIntent()

    suspend fun onSignInResult(data: Intent?): Result<Unit> {
        val result = auth.handleSignInResult(data)
        if (result.isSuccess) {
            val name = graph.accountName()
            switchTo(Provider.ONEDRIVE, name)
            requestSync(manual = true)
        }
        return result
    }

    // ---------------- Google Drive ----------------

    /** Erster Schritt der Google-Anmeldung. Liefert ein Ergebnis mit Auflösung, wenn Google nachfragen muss. */
    suspend fun startGoogle(): AuthorizationResult {
        val result = google.authorize()
        if (!result.hasResolution()) finishGoogle(result)
        return result
    }

    fun googleResultFromIntent(data: Intent?): AuthorizationResult = google.resultFromIntent(data)

    suspend fun finishGoogle(result: AuthorizationResult) {
        val token = result.accessToken ?: throw IllegalStateException("Google hat keinen Zugriff erteilt.")
        google.remember(token)
        val name = GoogleDriveClient(http, google).accountName()
        switchTo(Provider.GOOGLE_DRIVE, name)
        google.remember(token)
        requestSync(manual = true)
    }

    // ---------------- Nextcloud und Synology ----------------

    /**
     * Prüft die Zugangsdaten, legt den Ordner `Apps/re.list` an und verbindet. Bei Nextcloud genügt die
     * Serveradresse; bei der Synology die WebDAV-Adresse mit freigegebenem Ordner (z. B. `https://nas:5006/home`).
     */
    suspend fun connectWebDav(p: Provider, server: String, user: String, password: String) {
        val input = server.trim().let { if (it.contains("://")) it else "https://$it" }
        val parsed = input.toHttpUrlOrNull() ?: throw IllegalArgumentException("Die Adresse ist ungültig.")
        val base = if (p == Provider.NEXTCLOUD) {
            val id = WebDavClient.nextcloudUserId(http, WebDavClient.nextcloudRoot(parsed), user.trim(), password)
            WebDavClient.baseUrl(input, id)
        } else {
            WebDavClient.baseUrl(input, null)
        } ?: throw IllegalArgumentException("Die Adresse ist ungültig.")
        WebDavClient(http, base, user.trim(), password, p.label).check()
        accounts.saveWebDav(WebDavAccount(base.toString(), user.trim(), password))
        switchTo(p, "${user.trim()} auf ${base.host}")
        requestSync(manual = true)
    }

    /** Trennen. Die Listen bleiben auf dem Gerät; die Verbindungen zum Ziel werden vergessen. */
    fun signOut() {
        switchTo(null, null)
        auth.signOut()
        accounts.clear()
    }

    /** Folgt einer geteilten Liste über ihren Freigabelink. */
    suspend fun addShared(url: String): String {
        requireOneDrive("Geteilte Listen gehen nur, wenn re.list mit OneDrive verbunden ist.")
        return engine.addShared(url)
    }

    /** Lädt die Liste falls nötig hoch und erstellt einen Bearbeitungslink. */
    suspend fun shareLink(listId: String): String {
        requireOneDrive("Teilen geht nur, wenn re.list mit OneDrive verbunden ist (Einstellungen).")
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

    private fun requireOneDrive(text: String) {
        if (accounts.provider.value != Provider.ONEDRIVE || !auth.signedIn.value) throw SharedListException(text)
    }

    fun isShared(listId: String): Boolean = meta.data.value.links[listId]?.own == false

    companion object {
        private const val CHANGE_DELAY_MS = 3000L
    }
}
