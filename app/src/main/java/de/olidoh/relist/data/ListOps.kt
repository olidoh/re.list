package de.olidoh.relist.data

/*
 * Änderungen an einer Liste als reine Funktionen. Sie verändern nichts, sondern liefern eine neue Liste,
 * die anschließend im ListStore gespeichert wird. Jede Änderung setzt die Zeitstempel, die das Zusammenführen
 * mit OneDrive braucht (siehe Merge.kt).
 */

private fun RList.mapSection(sectionId: String, change: (Section) -> Section): RList =
    copy(sections = sections.map { if (it.id == sectionId) change(it) else it })

private fun Section.mapEntry(entryId: String, change: (Entry) -> Entry): Section =
    copy(entries = entries.map { if (it.id == entryId) change(it).copy(updatedAt = now()) else it })

/** ID der Standard-Rubrik; fest je Liste, damit zwei Geräte dieselbe anlegen. */
fun defaultSectionId(listId: String) = "$listId-default"

fun RList.rename(name: String): RList {
    val n = name.trim()
    return if (n.isEmpty() || n == this.name) this else copy(name = n, metaUpdatedAt = now())
}

/**
 * Fügt eine Rubrik am Ende hinzu. Ist die Liste noch leer und hat nur die unbenannte Standard-Rubrik, bekommt diese
 * den Namen, damit keine leere „Ohne Rubrik“ übrig bleibt.
 */
fun RList.addSection(name: String): RList {
    val n = name.trim()
    if (n.isEmpty()) return this
    val only = sections.singleOrNull()
    return if (only != null && only.name.isBlank() && only.entries.isEmpty()) renameSection(only.id, n)
    else copy(sections = sections + Section(name = n), orderUpdatedAt = now())
}

fun RList.renameSection(sectionId: String, name: String): RList =
    mapSection(sectionId) { it.copy(name = name.trim(), updatedAt = now()) }

/** Entfernt eine Rubrik samt Einträgen. Eine Einkaufsliste behält immer mindestens eine (leere) Rubrik. */
fun RList.removeSection(sectionId: String): RList {
    val section = sections.firstOrNull { it.id == sectionId } ?: return this
    val t = now()
    val rest = sections.filterNot { it.id == sectionId }
    return copy(
        sections = rest.ifEmpty { listOf(Section(id = newId())) },
        deletedSections = deletedSections + (sectionId to t),
        deletedEntries = deletedEntries + section.entries.associate { it.id to t },
        orderUpdatedAt = t,
    )
}

/** Verschiebt eine Rubrik um [delta] Plätze (−1 = nach oben, +1 = nach unten). */
fun RList.moveSection(sectionId: String, delta: Int): RList {
    val from = sections.indexOfFirst { it.id == sectionId }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, sections.lastIndex)
    if (to == from) return this
    val list = sections.toMutableList()
    list.add(to, list.removeAt(from))
    return copy(sections = list, orderUpdatedAt = now())
}

/**
 * Fügt einen Eintrag am Ende der offenen Einträge hinzu. Gibt es in der Rubrik schon einen erledigten Eintrag mit
 * demselben Text, wird dieser wieder geöffnet statt doppelt angelegt. Ein bereits offener gleicher Eintrag bleibt
 * unverändert.
 */
fun RList.addEntry(sectionId: String, text: String): RList {
    val t = text.trim()
    if (t.isEmpty()) return this
    val s = sections.firstOrNull { it.id == sectionId } ?: return this
    val same = s.entries.firstOrNull { it.text.equals(t, ignoreCase = true) }
    return when {
        same == null -> mapSection(sectionId) { it.copy(entries = it.entries + Entry(text = t)) }
        !same.checked -> this
        else -> mapSection(sectionId) {
            it.copy(entries = it.entries.filterNot { e -> e.id == same.id } +
                same.copy(text = t, checked = false, checkedAt = 0, updatedAt = now()))
        }
    }
}

/** Hakt einen Eintrag ab (er wandert durchgestrichen ans Ende) oder öffnet ihn wieder (an seinem alten Platz). */
fun RList.setChecked(sectionId: String, entryId: String, checked: Boolean): RList = mapSection(sectionId) { s ->
    s.mapEntry(entryId) { it.copy(checked = checked, checkedAt = if (checked) now() else 0) }
}

fun RList.editEntry(sectionId: String, entryId: String, text: String): RList {
    val t = text.trim()
    if (t.isEmpty()) return this
    return mapSection(sectionId) { s -> s.mapEntry(entryId) { it.copy(text = t) } }
}

fun RList.removeEntry(sectionId: String, entryId: String): RList =
    mapSection(sectionId) { s -> s.copy(entries = s.entries.filterNot { it.id == entryId }) }
        .copy(deletedEntries = deletedEntries + (entryId to now()))

/** Verschiebt einen Eintrag in eine andere Rubrik (dort ans Ende). Die ID bleibt, daher keine Löschmarkierung. */
fun RList.moveEntry(fromSectionId: String, entryId: String, toSectionId: String): RList {
    if (fromSectionId == toSectionId) return this
    val entry = sections.firstOrNull { it.id == fromSectionId }?.entries?.firstOrNull { it.id == entryId } ?: return this
    if (sections.none { it.id == toSectionId }) return this
    return mapSection(fromSectionId) { s -> s.copy(entries = s.entries.filterNot { it.id == entryId }) }
        .mapSection(toSectionId) { it.copy(entries = it.entries + entry.copy(updatedAt = now())) }
}

/** Entfernt die erledigten Einträge einer Rubrik oder, ohne [sectionId], der ganzen Liste. */
fun RList.clearDone(sectionId: String? = null): RList {
    val t = now()
    val removed = sections
        .filter { sectionId == null || it.id == sectionId }
        .flatMap { s -> s.entries.filter { it.checked } }
    if (removed.isEmpty()) return this
    val ids = removed.map { it.id }.toSet()
    return copy(
        sections = sections.map { s -> s.copy(entries = s.entries.filterNot { it.id in ids }) },
        deletedEntries = deletedEntries + ids.associateWith { t },
    )
}

fun RList.setNote(text: String): RList = if (text == note) this else copy(note = text, noteUpdatedAt = now())

fun RList.setColor(color: Int): RList = if (color == this.color) this else copy(color = color, metaUpdatedAt = now())

/** Löschmarkierung für die ganze Liste. */
fun RList.markDeleted(): RList =
    copy(deleted = true, sections = emptyList(), note = "", metaUpdatedAt = now(), deletedEntries = emptyMap(), deletedSections = emptyMap())
