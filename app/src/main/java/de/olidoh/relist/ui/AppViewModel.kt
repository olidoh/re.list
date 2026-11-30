package de.olidoh.relist.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.olidoh.relist.container
import de.olidoh.relist.data.ListType
import de.olidoh.relist.data.RList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface Screen {
    data object Home : Screen
    data class Open(val listId: String) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = app.container.store

    /** Sichtbare Listen in der Reihenfolge der Startseite. */
    val lists: StateFlow<List<RList>> = store.all
        .map { visible(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, visible(store.all.value))

    var screen by mutableStateOf<Screen>(Screen.Home)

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
}
