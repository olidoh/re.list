package de.olidoh.relist.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.olidoh.relist.container
import de.olidoh.relist.data.ListType
import de.olidoh.relist.data.RList
import de.olidoh.relist.sync.CloudException
import de.olidoh.relist.sync.Provider
import de.olidoh.relist.sync.ShareLinks
import de.olidoh.relist.sync.SyncMetaData
import de.olidoh.relist.sync.SyncState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data class Open(val listId: String) : Screen
    data object Settings : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = app.container.store
    private val sync = app.container.sync

    /** Sichtbare Listen in der Reihenfolge der Startseite. */
    val lists: StateFlow<List<RList>> = store.all
        .map { visible(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, visible(store.all.value))

    val signedIn: StateFlow<Boolean> = sync.signedIn
    val syncState: StateFlow<SyncState> = sync.state
    val syncMeta: StateFlow<SyncMetaData> = sync.meta.data
    val provider: StateFlow<Provider?> = sync.provider

    var screen by mutableStateOf<Screen>(Screen.Home)

    /** Kurze Meldung unten am Bildschirm. */
    var message by mutableStateOf<String?>(null)

    /** Eine Aktion mit der Cloud läuft (Verbinden, Teilen, geteilte Liste hinzufügen). */
    var busy by mutableStateOf(false)
        private set

    init {
        sync.onMessage = { message = it }
    }

    override fun onCleared() {
        sync.onMessage = null
    }

    private fun visible(all: List<RList>) = all.filter { !it.deleted }.sortedBy { it.position }

    fun open(listId: String) {
        if (store.get(listId) != null) screen = Screen.Open(listId)
    }

    fun goHome() {
        screen = Screen.Home
    }

    fun create(name: String, type: ListType) {
        val list = RList(name = name.trim(), type = type)
        store.put(list)
        screen = Screen.Open(list.id)
    }

    fun change(listId: String, change: (RList) -> RList) = store.update(listId, change)

    fun delete(listId: String) {
        store.delete(listId)
        screen = Screen.Home
    }

    // ---------------- OneDrive ----------------

    fun hasClientId(): Boolean = sync.auth.hasClientId()

    fun signInIntent(): Intent = sync.signInIntent()

    fun onSignInResult(data: Intent?) {
        viewModelScope.launch {
            sync.onSignInResult(data).exceptionOrNull()?.let { message = "Anmeldung fehlgeschlagen: ${it.message}" }
        }
    }

    fun signOut() {
        val label = provider.value?.label ?: "Cloud"
        sync.signOut()
        message = "Von $label getrennt. Die Listen bleiben auf diesem Gerät."
    }

    // ---------------- Google Drive, Nextcloud, Synology ----------------

    /** Startet die Google-Anmeldung; muss Google nachfragen, zeigt [resolve] den Dialog von Google an. */
    fun connectGoogle(resolve: (PendingIntent) -> Unit) = runBusy {
        val result = sync.startGoogle()
        val pending = result.pendingIntent
        if (result.hasResolution() && pending != null) {
            resolve(pending)
        } else {
            message = "Mit Google Drive verbunden."
        }
    }

    fun onGoogleResult(data: Intent?) = runBusy {
        sync.finishGoogle(sync.googleResultFromIntent(data))
        message = "Mit Google Drive verbunden."
    }

    fun connectWebDav(target: Provider, server: String, user: String, password: String, onDone: () -> Unit) = runBusy {
        sync.connectWebDav(target, server, user, password)
        onDone()
        message = "Mit ${target.label} verbunden."
    }

    fun syncNow() = sync.requestSync(manual = true)

    /** Beim Öffnen der App still im Hintergrund abgleichen. */
    fun syncOnStart() = sync.requestSync()

    fun isShared(listId: String): Boolean = syncMeta.value.links[listId]?.own == false

    /** Erstellt einen Freigabelink und übergibt den Text zum Weitergeben. */
    fun share(list: RList, onReady: (String) -> Unit) = runBusy {
        val url = sync.shareLink(list.id)
        onReady(ShareLinks.message(list.name, url))
    }

    /** Folgt einer geteilten Liste; [text] darf eine ganze Nachricht mit Link sein. */
    fun addShared(text: String) {
        val url = ShareLinks.find(text) ?: text.trim().takeIf { it.startsWith("https://") }
        if (url == null) {
            message = "In dem Text wurde kein OneDrive-Link gefunden."
            return
        }
        runBusy {
            val id = sync.addShared(url)
            message = "Geteilte Liste hinzugefügt."
            open(id)
        }
    }

    /** Legt ein Widget für diese Liste auf den Startbildschirm. */
    fun addWidget(listId: String) {
        val ok = de.olidoh.relist.widget.WidgetPin.request(getApplication(), listId)
        if (!ok) {
            message = "Dein Startbildschirm unterstützt das nicht. Lange auf den Startbildschirm tippen › Widgets › re.list."
        }
    }

    fun unfollow(listId: String) {
        sync.unfollow(listId)
        screen = Screen.Home
        message = "Du folgst der Liste nicht mehr. Bei den anderen bleibt sie erhalten."
    }

    /** Verständliche Meldung für typische Verbindungsfehler. */
    private fun describe(e: Exception): String = when {
        e is ApiException && e.statusCode == CommonStatusCodes.DEVELOPER_ERROR ->
            "Google Drive ist für re.list noch nicht freigeschaltet (OAuth-Client im Google-Cloud-Projekt fehlt " +
                "oder der SHA-1-Fingerabdruck passt nicht)."
        e is ApiException && e.statusCode == CommonStatusCodes.CANCELED -> "Google-Anmeldung abgebrochen."
        e is ApiException -> "Google-Anmeldung fehlgeschlagen (Code ${e.statusCode})."
        e is java.net.UnknownHostException -> "Server nicht gefunden. Adresse prüfen."
        e is javax.net.ssl.SSLException ->
            "Sichere Verbindung nicht möglich. Hat der Server ein gültiges Zertifikat (nicht selbst signiert)?"
        e is java.net.ConnectException || e is java.net.SocketTimeoutException ->
            "Server nicht erreichbar. Adresse, Port und Internetverbindung prüfen."
        e is CloudException -> e.message ?: "Fehler ${e.code}"
        else -> e.message ?: e.javaClass.simpleName
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            try {
                block()
            } catch (e: Exception) {
                message = describe(e)
            } finally {
                busy = false
            }
        }
    }
}
