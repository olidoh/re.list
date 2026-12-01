package de.olidoh.relist

import android.app.Application
import android.content.Context
import de.olidoh.relist.data.ListStore
import de.olidoh.relist.sync.AuthManager
import de.olidoh.relist.sync.CloudAccounts
import de.olidoh.relist.sync.GoogleAuth
import de.olidoh.relist.sync.GraphClient
import de.olidoh.relist.sync.SyncManager
import de.olidoh.relist.sync.SyncMeta
import de.olidoh.relist.sync.SyncWorker
import de.olidoh.relist.widget.WidgetPrefs
import de.olidoh.relist.widget.refreshWidgets
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class RelistApp : Application() {
    lateinit var container: Container
        private set

    override fun onCreate() {
        super.onCreate()
        container = Container(this)
        container.startBackgroundWork(this)
    }
}

class Container(context: Context) {
    /** Lebt so lange wie die App, damit ein Abgleich nicht abbricht, wenn ein Bildschirm geschlossen wird. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val store = ListStore(context)
    val auth = AuthManager(context)
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
    val graph = GraphClient(http, auth)
    val meta = SyncMeta(context)
    val accounts = CloudAccounts(context, auth.signedIn.value)
    val google = GoogleAuth(context)
    val sync = SyncManager(appScope, store, auth, graph, meta, accounts, google, http)
    val widgets = WidgetPrefs(context)

    /** Widgets nach jeder Änderung neu zeichnen und regelmäßig im Hintergrund synchronisieren. */
    @OptIn(FlowPreview::class)
    fun startBackgroundWork(context: Context) {
        val app = context.applicationContext
        appScope.launch {
            combine(store.all, widgets.map) { a, b -> a to b }
                .drop(1)
                .debounce(500)
                .collect { runCatching { refreshWidgets(app) } }
        }
        appScope.launch {
            sync.signedIn.collect { if (it) SyncWorker.schedulePeriodic(app) }
        }
    }
}

val Context.container: Container get() = (applicationContext as RelistApp).container
