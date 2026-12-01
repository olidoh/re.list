package de.olidoh.relist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.olidoh.relist.data.ListType

@Composable
fun RelistRoot(vm: AppViewModel, onSignIn: () -> Unit, onGoogle: () -> Unit, onShareText: (String) -> Unit) {
    val lists by vm.lists.collectAsStateWithLifecycle()
    val meta by vm.syncMeta.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        val m = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(m)
        vm.message = null
    }
    Box(Modifier.fillMaxSize()) {
        when (val s = vm.screen) {
            Screen.Home -> HomeScreen(vm, lists, sharedIds = meta.links.filterValues { !it.own }.keys)
            Screen.Settings -> {
                BackHandler { vm.goHome() }
                SettingsScreen(vm, onSignIn, onGoogle)
            }
            is Screen.Open -> {
                BackHandler { vm.goHome() }
                val list = lists.firstOrNull { it.id == s.listId }
                val shared = meta.links[s.listId]?.own == false
                if (list == null) {
                    LaunchedEffect(s.listId) { vm.goHome() }
                } else when (list.type) {
                    ListType.SHOPPING -> ShoppingScreen(vm, list, shared, onShareText)
                    ListType.NOTE -> NoteScreen(vm, list, shared, onShareText)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 80.dp))
    }
}
