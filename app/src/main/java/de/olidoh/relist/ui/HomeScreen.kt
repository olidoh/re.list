package de.olidoh.relist.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.olidoh.relist.data.ListType
import de.olidoh.relist.data.RList
import de.olidoh.relist.sync.SyncState

@Composable
fun HomeScreen(vm: AppViewModel, lists: List<RList>, sharedIds: Set<String>) {
    var creating by remember { mutableStateOf(false) }
    var addingShared by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val signedIn by vm.signedIn.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            RelistTopBar(
                title = { Text("re.list") },
                actions = {
                    if (signedIn) {
                        IconButton(onClick = { vm.syncNow() }, enabled = syncState != SyncState.Running) {
                            Icon(Icons.Filled.Sync, contentDescription = "Synchronisieren")
                        }
                    }
                    IconButton(onClick = { vm.screen = Screen.Settings }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Einstellungen")
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Menü") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Geteilte Liste hinzufügen") },
                                onClick = { menu = false; addingShared = true },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Neue Liste") },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (syncState == SyncState.Running || vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!signedIn) {
                Card(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp).clickable { vm.screen = Screen.Settings },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Text(
                        "Noch nicht synchronisiert – die Listen liegen nur auf diesem Gerät. Tippen, um OneDrive, Nextcloud " +
                            "oder eine Synology zu verbinden.",
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            (syncState as? SyncState.Failed)?.let { failed ->
                Text(
                    failed.message,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            HomeContent(vm, lists, sharedIds)
        }
    }
    if (creating) {
        NewListDialog(onDismiss = { creating = false }) { name, type ->
            creating = false
            vm.create(name, type)
        }
    }
    if (addingShared) {
        TextInputDialog(
            title = "Geteilte Liste hinzufügen",
            label = "Freigabelink oder ganze Nachricht",
            confirmLabel = "Hinzufügen",
            singleLine = false,
            keyboardType = KeyboardType.Uri,
            onDismiss = { addingShared = false },
        ) { text ->
            addingShared = false
            vm.addShared(text)
        }
    }
}

@Composable
private fun ColumnScope.HomeContent(vm: AppViewModel, lists: List<RList>, sharedIds: Set<String>) {
    run {
        if (lists.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Noch keine Listen. Lege eine Einkaufsliste oder einen Notizzettel an.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(lists, key = { it.id }) { list ->
                    val shared = list.id in sharedIds
                    when (list.type) {
                        ListType.SHOPPING -> ShoppingCard(list, shared) { vm.open(list.id) }
                        ListType.NOTE -> NoteCard(list, shared) { vm.open(list.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingCard(list: RList, shared: Boolean, onClick: () -> Unit) {
    val open = list.sections.flatMap { it.open }
    Card(Modifier.fillMaxWidth().heightIn(min = 140.dp).clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    list.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (shared) Icon(Icons.Outlined.People, contentDescription = "Geteilt von einer anderen Person")
            }
            Text(
                when (open.size) {
                    0 -> "Alles erledigt"
                    1 -> "1 offen"
                    else -> "${open.size} offen"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            open.take(4).forEach {
                Text("• ${it.text}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (open.size > 4) {
                Text("…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NoteCard(list: RList, shared: Boolean, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().heightIn(min = 140.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = postItColor(list.color), contentColor = postItInk(postItColor(list.color))),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.StickyNote2, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    list.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (shared) Icon(Icons.Outlined.People, contentDescription = "Geteilt von einer anderen Person")
            }
            Text(
                list.note.ifBlank { "Leer" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
