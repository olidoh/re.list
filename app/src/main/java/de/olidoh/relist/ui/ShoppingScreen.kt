package de.olidoh.relist.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.olidoh.relist.data.*

private data class EditTarget(val sectionId: String, val entry: Entry)

@Composable
fun ShoppingScreen(vm: AppViewModel, list: RList, shared: Boolean, onShareText: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var addingSection by remember { mutableStateOf(false) }
    var renamingSection by remember { mutableStateOf<Section?>(null) }
    var deletingSection by remember { mutableStateOf<Section?>(null) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    val change: ((RList) -> RList) -> Unit = { f -> vm.change(list.id, f) }
    val multi = list.sections.size > 1

    Scaffold(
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
                            DropdownMenuItem(text = { Text("Rubrik hinzufügen") }, onClick = { menu = false; addingSection = true })
                            DropdownMenuItem(
                                text = { Text("Erledigte entfernen") },
                                enabled = list.doneCount > 0,
                                onClick = { menu = false; change { it.clearDone() } },
                            )
                            DropdownMenuItem(text = { Text("Teilen") }, onClick = { menu = false; vm.share(list, onShareText) })
                            DropdownMenuItem(text = { Text("Widget auf Startbildschirm") }, onClick = { menu = false; vm.addWidget(list.id) })
                            DropdownMenuItem(text = { Text("Liste umbenennen") }, onClick = { menu = false; renaming = true })
                            DropdownMenuItem(
                                text = { Text(if (shared) "Nicht mehr folgen" else "Liste löschen") },
                                onClick = { menu = false; deleting = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (vm.busy) LinearProgressIndicator(Modifier.padding(padding).fillMaxWidth())
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        ) {
            list.sections.forEachIndexed { index, section ->
                if (multi || section.name.isNotBlank()) {
                    item(key = "h-${section.id}") {
                        SectionHeader(
                            section = section,
                            canMoveUp = index > 0,
                            canMoveDown = index < list.sections.lastIndex,
                            modifier = Modifier.animateItem(),
                            onRename = { renamingSection = section },
                            onMove = { delta -> change { it.moveSection(section.id, delta) } },
                            onClearDone = { change { it.clearDone(section.id) } },
                            onDelete = {
                                if (section.entries.isEmpty()) change { it.removeSection(section.id) }
                                else deletingSection = section
                            },
                        )
                    }
                }
                items(section.open, key = { it.id }) { entry ->
                    EntryRow(
                        entry = entry,
                        modifier = Modifier.animateItem(),
                        onToggle = { checked -> change { it.setChecked(section.id, entry.id, checked) } },
                        onEdit = { editing = EditTarget(section.id, entry) },
                    )
                }
                item(key = "a-${section.id}") {
                    AddEntryField(onAdd = { text -> change { it.addEntry(section.id, text) } })
                }
                items(section.done, key = { it.id }) { entry ->
                    EntryRow(
                        entry = entry,
                        modifier = Modifier.animateItem(),
                        onToggle = { checked -> change { it.setChecked(section.id, entry.id, checked) } },
                        onEdit = { editing = EditTarget(section.id, entry) },
                    )
                }
            }
            item(key = "add-section") {
                TextButton(onClick = { addingSection = true }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Rubrik hinzufügen")
                }
            }
        }
    }

    if (renaming) {
        TextInputDialog(title = "Liste umbenennen", initial = list.name, onDismiss = { renaming = false }) { name ->
            renaming = false
            change { it.rename(name) }
        }
    }
    if (deleting) {
        DeleteOrUnfollowDialog(vm, list, shared) { deleting = false }
    }
    if (addingSection) {
        TextInputDialog(
            title = "Neue Rubrik",
            label = "Name, z. B. Einkaufen bei …",
            confirmLabel = "Hinzufügen",
            onDismiss = { addingSection = false },
        ) { name ->
            addingSection = false
            change { it.addSection(name) }
        }
    }
    renamingSection?.let { section ->
        TextInputDialog(title = "Rubrik umbenennen", initial = section.name, onDismiss = { renamingSection = null }) { name ->
            renamingSection = null
            change { it.renameSection(section.id, name) }
        }
    }
    deletingSection?.let { section ->
        ConfirmDialog(
            title = "Rubrik löschen?",
            text = "„${section.name.ifBlank { "Ohne Rubrik" }}“ wird mit ${section.entries.size} Einträgen gelöscht.",
            onDismiss = { deletingSection = null },
        ) {
            deletingSection = null
            change { it.removeSection(section.id) }
        }
    }
    editing?.let { target ->
        EditEntryDialog(
            target = target,
            sections = list.sections,
            onDismiss = { editing = null },
            onDelete = {
                editing = null
                change { it.removeEntry(target.sectionId, target.entry.id) }
            },
            onSave = { text, sectionId ->
                editing = null
                change { it.editEntry(target.sectionId, target.entry.id, text).moveEntry(target.sectionId, target.entry.id, sectionId) }
            },
        )
    }
}

@Composable
private fun SectionHeader(
    section: Section,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    modifier: Modifier,
    onRename: () -> Unit,
    onMove: (Int) -> Unit,
    onClearDone: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val open = section.entries.count { !it.checked }
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            section.name.ifBlank { "Ohne Rubrik" },
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (open > 0) {
            Text("$open", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Rubrik-Menü", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Umbenennen") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Nach oben") }, enabled = canMoveUp, onClick = { menu = false; onMove(-1) })
                DropdownMenuItem(text = { Text("Nach unten") }, enabled = canMoveDown, onClick = { menu = false; onMove(1) })
                DropdownMenuItem(
                    text = { Text("Erledigte entfernen") },
                    enabled = section.entries.any { it.checked },
                    onClick = { menu = false; onClearDone() },
                )
                DropdownMenuItem(text = { Text("Rubrik löschen") }, onClick = { menu = false; onDelete() })
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun EntryRow(entry: Entry, modifier: Modifier, onToggle: (Boolean) -> Unit, onEdit: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable { onToggle(!entry.checked) }.padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = entry.checked, onCheckedChange = { onToggle(it) })
        Text(
            entry.text,
            Modifier.weight(1f).padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (entry.checked) TextDecoration.LineThrough else null,
            color = if (entry.checked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.onSurface,
        )
        IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Bearbeiten", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddEntryField(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
    }
    TextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text("Eintrag hinzufügen") },
        leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        // Tastatur bleibt offen, damit man gleich den nächsten Eintrag tippen kann
        keyboardActions = KeyboardActions(onDone = { submit() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

@Composable
private fun EditEntryDialog(
    target: EditTarget,
    sections: List<Section>,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    val initial = target.entry.text
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    var sectionId by remember { mutableStateOf(target.sectionId) }
    val ok = value.text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eintrag bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (ok) onSave(value.text, sectionId) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (sections.size > 1) {
                    Text("Rubrik", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                    sections.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().selectable(selected = s.id == sectionId, onClick = { sectionId = s.id }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = s.id == sectionId, onClick = { sectionId = s.id })
                            Text(s.name.ifBlank { "Ohne Rubrik" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value.text, sectionId) }, enabled = ok) { Text("Speichern") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Löschen", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Abbrechen") }
            }
        },
    )
}
