package de.olidoh.relist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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
    var picking by remember { mutableStateOf(false) }
    val paper = postItColor(list.color)
    val ink = postItInk(paper)

    Scaffold(
        containerColor = paper,
        contentColor = ink,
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
            val custom = isCustomPostItColor(list.color)
            val selectedColor = if (custom) -1 else list.color.mod(PostItColors.size)
            val colorScroll = rememberScrollState()
            // Beim Öffnen zur gewählten Farbe scrollen, falls sie außerhalb des sichtbaren Bereichs liegt
            val density = LocalDensity.current
            LaunchedEffect(list.id) {
                val pos = if (custom) PostItPickerOrder.size else PostItPickerOrder.indexOf(selectedColor).coerceAtLeast(0)
                val step = with(density) { 40.dp.toPx() }
                colorScroll.scrollTo((pos * step - step * 2).toInt().coerceAtLeast(0))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(colorScroll)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PostItPickerOrder.forEach { index ->
                    val selected = index == selectedColor
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(PostItColors[index])
                            .border(if (selected) 3.dp else 1.dp, if (selected) ink else ink.copy(alpha = 0.3f), CircleShape)
                            .clickable { vm.change(list.id) { it.setColor(index) } }
                            .semantics {
                                contentDescription = "Farbe ${PostItColorNames[index]}" + if (selected) ", ausgewählt" else ""
                            },
                    )
                }
                if (custom) {
                    // Die eigene Farbe als ausgewählter Punkt; Tippen öffnet die Farbwahl
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(paper)
                            .border(3.dp, ink, CircleShape)
                            .clickable { picking = true }
                            .semantics { contentDescription = "Eigene Farbe ${paper.toHex()}, ausgewählt" },
                    )
                }
                // Farbtablett mit HEX-Eingabe
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, ink.copy(alpha = 0.5f), CircleShape)
                        .clickable { picking = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Palette, contentDescription = "Eigene Farbe wählen", tint = ink, modifier = Modifier.size(20.dp))
                }
            }
            TextField(
                value = text,
                onValueChange = { newText ->
                    text = newText
                    vm.change(list.id) { it.setNote(newText) }
                },
                placeholder = { Text("Hier etwas notieren …", color = ink.copy(alpha = 0.5f)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = ink,
                    unfocusedTextColor = ink,
                    cursorColor = ink,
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
    if (picking) {
        ColorPickerDialog(initial = paper, onDismiss = { picking = false }) { color ->
            picking = false
            vm.change(list.id) { it.setColor(customPostItColorValue(color)) }
        }
    }
    if (deleting) {
        DeleteOrUnfollowDialog(vm, list, shared) { deleting = false }
    }
}
