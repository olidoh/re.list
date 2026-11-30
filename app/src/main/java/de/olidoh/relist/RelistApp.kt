package de.olidoh.relist

import android.app.Application
import android.content.Context
import de.olidoh.relist.data.ListStore

class RelistApp : Application() {
    lateinit var container: Container
        private set

    override fun onCreate() {
        super.onCreate()
        container = Container(this)
    }
}

class Container(context: Context) {
    val store = ListStore(context)
}

val Context.container: Container get() = (applicationContext as RelistApp).container
