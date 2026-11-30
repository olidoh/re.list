package de.olidoh.relist.data

/*
 * Änderungen an einer Liste als reine Funktionen. Sie verändern nichts, sondern liefern eine neue Liste,
 * die anschließend im ListStore gespeichert wird.
 */

private fun RList.mapSection(sectionId: String, change: (Section) -> Section): RList =
    copy(sections = sections.map { if (it.id == sectionId) change(it).copy(updatedAt = now()) else it })

private fun Section.mapEntry(entryId: String, change: (Entry) -> Entry): Section =
    copy(entries = entries.map { if (it.id == entryId) change(it).copy(updatedAt = now()) else it })

fun RList.rename(name: String): RList = copy(name = name.trim().ifEmpty { this.name })

/**
 * Fügt eine Rubrik am Ende hinzu. Ist die Liste noch leer und hat nur die unbenannte Standard-Rubrik, bekommt diese
 * den Namen, damit keine leere „Ohne Rubrik“ übrig bleibt.
 */
fun RList.addSection(name: String): RList {
    val n = name.trim()
    if (n.isEmpty()) return this
    val only = sections.singleOrNull()
    return if (only != null && only.name.isBlank() && only.entries.isEmpty()) renameSection(only.id, n)
    else copy(sections = sections + Section(name = n))
}

fun RList.renameSection(sectionId: String, name: String): RList = mapSection(sectionId) { it.copy(name = name.trim()) }

/** Entfernt eine Rubrik samt Einträgen. Eine Einkaufsliste behält immer mindestens eine (leere) Rubrik. */
fun RList.removeSection(sectionId: String): RList =
    copy(sections = sections.filterNot { it.id == sectionId }.ifEmpty { listOf(Section()) })

/** Verschiebt eine Rubrik um [delta] Plätze (−1 = nach oben, +1 = nach unten). */
fun RList.moveSection(sectionId: String, delta: Int): RList {
    val from = sections.indexOfFirst { it.id == sectionId }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, sections.lastIndex)
    if (to == from) return this
    val list = sections.toMutableList()
    list.add(to, list.removeAt(from))
    return copy(sections = list)
}

/**
 * Fügt einen Eintrag am Ende der offenen Einträge hinzu. Gibt es in der Rubrik schon einen erledigten Eintrag mit
 * demselben Text, wird dieser wieder geöffnet statt doppelt angelegt. Ein bereits offener gleicher Eintrag bleibt
 * unverändert.
 */
fun RList.addEntry(sectionId: String, text: String): RList {
    val t = text.trim()
    if (t.isEmpty()) return this
    return mapSection(sectionId) { s ->
        val same = s.entries.firstOrNull { it.text.equals(t, ignoreCase = true) }
        when {
            same == null -> s.copy(entries = s.entries + Entry(text = t))
            !same.checked -> s
            else -> s.copy(entries = s.entries.filterNot { it.id == same.id } +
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

/** Verschiebt einen Eintrag in eine andere Rubrik (dort ans Ende). */
fun RList.moveEntry(fromSectionId: String, entryId: String, toSectionId: String): RList {
    if (fromSectionId == toSectionId) return this
    val entry = sections.firstOrNull { it.id == fromSectionId }?.entries?.firstOrNull { it.id == entryId } ?: return this
    if (sections.none { it.id == toSectionId }) return this
    return removeEntry(fromSectionId, entryId)
        .mapSection(toSectionId) { it.copy(entries = it.entries + entry.copy(updatedAt = now())) }
}

/** Entfernt die erledigten Einträge einer Rubrik oder, ohne [sectionId], der ganzen Liste. */
fun RList.clearDone(sectionId: String? = null): RList = copy(
    sections = sections.map { s ->
        if ((sectionId == null || s.id == sectionId) && s.entries.any { it.checked }) {
            s.copy(entries = s.entries.filterNot { it.checked }, updatedAt = now())
        } else s
    },
)

fun RList.setNote(text: String): RList = copy(note = text)

fun RList.setColor(color: Int): RList = copy(color = color)
