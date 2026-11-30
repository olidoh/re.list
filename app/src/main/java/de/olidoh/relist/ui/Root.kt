package de.olidoh.relist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.olidoh.relist.data.ListType

@Composable
fun RelistRoot(vm: AppViewModel) {
    val lists by vm.lists.collectAsStateWithLifecycle()
    when (val s = vm.screen) {
        Screen.Home -> HomeScreen(vm, lists)
        is Screen.Open -> {
            BackHandler { vm.goHome() }
            val list = lists.firstOrNull { it.id == s.listId }
            if (list == null) {
                LaunchedEffect(s.listId) { vm.goHome() }
            } else when (list.type) {
                ListType.SHOPPING -> ShoppingScreen(vm, list)
                ListType.NOTE -> NoteScreen(vm, list)
            }
        }
    }
}
