package de.olidoh.relist

import android.app.Application
import android.content.Context
import de.olidoh.relist.data.ListStore
import de.olidoh.relist.sync.AuthManager
import de.olidoh.relist.sync.GraphClient
import de.olidoh.relist.sync.SyncManager
import de.olidoh.relist.sync.SyncMeta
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
    val sync = SyncManager(appScope, store, auth, graph, meta)
}

val Context.container: Container get() = (applicationContext as RelistApp).container
