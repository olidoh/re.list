package de.olidoh.relist.data

/**
 * Führt zwei Fassungen derselben Liste zusammen, z. B. die auf dem Gerät und die in OneDrive, die eine andere Person
 * gleichzeitig geändert hat. Nichts geht verloren, solange nicht beide dasselbe geändert haben:
 *
 * - Einträge: je Eintrag gewinnt die zuletzt geänderte Fassung (Text, Haken, Rubrik).
 * - Gelöschte Einträge und Rubriken bleiben gelöscht, außer der Eintrag wurde danach noch geändert.
 * - Name und Farbe, Notiztext und Reihenfolge der Rubriken: jeweils die neuere Fassung.
 * - Wurde die Liste auf einer Seite gelöscht, ist sie gelöscht.
 */
object Merge {
    /** Löschmarkierungen werden nach dieser Zeit vergessen. */
    const val TOMBSTONE_MS = 60L * 24 * 60 * 60 * 1000

    fun lists(a: RList, b: RList, now: Long = now()): RList {
        require(a.id == b.id) { "Verschiedene Listen" }
        if (a == b) return a
        val meta = if (b.metaUpdatedAt > a.metaUpdatedAt) b else a
        val updatedAt = maxOf(a.updatedAt, b.updatedAt)
        if (a.deleted || b.deleted) {
            val del = if (a.deleted) a else b
            return del.copy(metaUpdatedAt = maxOf(a.metaUpdatedAt, b.metaUpdatedAt), updatedAt = updatedAt)
        }
        val noteSrc = if (b.noteUpdatedAt > a.noteUpdatedAt) b else a
        val orderSrc = if (b.orderUpdatedAt > a.orderUpdatedAt) b else a
        val orderOther = if (orderSrc === a) b else a

        val cutoff = now - TOMBSTONE_MS
        val deletedSections = tombstones(a.deletedSections, b.deletedSections, cutoff)
        val deletedEntries = tombstones(a.deletedEntries, b.deletedEntries, cutoff)

        // Rubriken: Reihenfolge der neueren Seite, Rubriken nur der anderen Seite hinten an
        val sectionIds = (orderSrc.sections.map { it.id } + orderOther.sections.map { it.id })
            .distinct()
            .filter { it !in deletedSections }

        // Einträge: je ID die neueste Fassung samt Rubrik; Reihenfolge erst a, dann nur in b vorhandene
        val all = entriesWithSection(a) + entriesWithSection(b)
        val best = HashMap<String, Pair<String, Entry>>()
        for ((sectionId, entry) in all) {
            val cur = best[entry.id]
            if (cur == null || entry.updatedAt > cur.second.updatedAt) best[entry.id] = sectionId to entry
        }
        val order = all.map { it.second.id }.distinct()

        var sections = sectionIds.map { sid ->
            val versions = listOfNotNull(a.sections.firstOrNull { it.id == sid }, b.sections.firstOrNull { it.id == sid })
            val base = versions.maxBy { it.updatedAt }
            base.copy(
                entries = order.mapNotNull { eid ->
                    val (sid2, entry) = best.getValue(eid)
                    val deletedAt = deletedEntries[eid]
                    entry.takeIf { sid2 == sid && (deletedAt == null || deletedAt < entry.updatedAt) }
                },
            )
        }
        if (sections.isEmpty() && a.type == ListType.SHOPPING) sections = listOf(Section(id = defaultSectionId(a.id), updatedAt = 0))

        return a.copy(
            name = meta.name,
            color = meta.color,
            position = meta.position,
            metaUpdatedAt = meta.metaUpdatedAt,
            note = noteSrc.note,
            noteUpdatedAt = noteSrc.noteUpdatedAt,
            orderUpdatedAt = orderSrc.orderUpdatedAt,
            sections = sections,
            deletedSections = deletedSections,
            deletedEntries = deletedEntries,
            createdAt = minOf(a.createdAt, b.createdAt),
            updatedAt = updatedAt,
        )
    }

    private fun entriesWithSection(l: RList): List<Pair<String, Entry>> =
        l.sections.flatMap { s -> s.entries.map { s.id to it } }

    private fun tombstones(a: Map<String, Long>, b: Map<String, Long>, cutoff: Long): Map<String, Long> {
        val out = HashMap<String, Long>()
        for ((k, v) in a) if (v >= cutoff) out[k] = v
        for ((k, v) in b) if (v >= cutoff) out[k] = maxOf(v, out[k] ?: 0)
        return out
    }
}
