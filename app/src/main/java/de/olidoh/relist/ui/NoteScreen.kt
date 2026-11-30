package de.olidoh.relist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.olidoh.relist.data.RList
import de.olidoh.relist.data.rename
import de.olidoh.relist.data.setColor
import de.olidoh.relist.data.setNote

/** Notizzettel wie ein Post-it: einfach drauflos schreiben, wird sofort gespeichert. */
@Composable
fun NoteScreen(vm: AppViewModel, list: RList, shared: Boolean, onShareText: (String) -> Unit) {
    var text by remember(list.id) { mutableStateOf(list.note) }
    var focused by remember { mutableStateOf(false) }
    // Änderungen aus der Synchronisierung übernehmen, aber nie mitten ins Tippen hinein
    LaunchedEffect(list.note, focused) {
        if (!focused && list.note != text) text = list.note
    }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val paper = postItColor(list.color)

    Scaffold(
        containerColor = paper,
        contentColor = PostItText,
        topBar = {
            RelistTopBar(
                title = { Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { vm.goHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Menü") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Teilen") }, onClick = { menu = false; vm.share(list, onShareText) })
                            DropdownMenuItem(text = { Text("Widget auf Startbildschirm") }, onClick = { menu = false; vm.addWidget(list.id) })
                            DropdownMenuItem(text = { Text("Zettel umbenennen") }, onClick = { menu = false; renaming = true })
                            DropdownMenuItem(
                                text = { Text(if (shared) "Nicht mehr folgen" else "Zettel löschen") },
                                onClick = { menu = false; deleting = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PostItColors.forEachIndexed { index, color ->
                    val selected = index == list.color.mod(PostItColors.size)
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (selected) 3.dp else 1.dp, if (selected) PostItText else PostItText.copy(alpha = 0.3f), CircleShape)
                            .clickable { vm.change(list.id) { it.setColor(index) } }
                            .semantics { contentDescription = "Farbe ${index + 1}" },
                    )
                }
            }
            TextField(
                value = text,
                onValueChange = { newText ->
                    text = newText
                    vm.change(list.id) { it.setNote(newText) }
                },
                placeholder = { Text("Hier etwas notieren …", color = PostItText.copy(alpha = 0.5f)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = PostItText),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = PostItText,
                    unfocusedTextColor = PostItText,
                    cursorColor = PostItText,
                ),
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp).onFocusChanged { focused = it.isFocused },
            )
        }
    }

    if (renaming) {
        TextInputDialog(title = "Zettel umbenennen", initial = list.name, onDismiss = { renaming = false }) { name ->
            renaming = false
            vm.change(list.id) { it.rename(name) }
        }
    }
    if (deleting) {
        DeleteOrUnfollowDialog(vm, list, shared) { deleting = false }
    }
}
