package de.olidoh.relist.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeTest {
    private var clock = 1_000_000L

    /** Gemeinsamer Ausgangsstand zweier Geräte. */
    private fun base(): RList {
        val list = RList(id = "L", name = "Einkauf", type = ListType.SHOPPING, createdAt = 1, updatedAt = 1)
            .addSection("Bei A").addSection("Bei B")
        val (a, b) = list.sections.map { it.id }
        val result = list.addEntry(a, "Milch").addEntry(a, "Brot").addEntry(b, "Nägel")
        // Änderungen in den Tests sollen sicher nach dem Ausgangsstand liegen (Zeitstempel in Millisekunden)
        later()
        return result
    }

    private fun RList.section(name: String) = sections.first { it.name == name }
    private fun RList.texts(name: String) = section(name).let { s -> (s.open + s.done).map { it.text } }
    private fun RList.entry(text: String) = sections.flatMap { it.entries }.first { it.text == text }
    private fun RList.sectionOf(text: String) = sections.first { s -> s.entries.any { it.text == text } }

    private fun later() { Thread.sleep(2) }

    @Test
    fun gleicheFassungBleibtGleich() {
        val l = base()
        assertEquals(l, Merge.lists(l, l))
    }

    @Test
    fun neueEintraegeBeiderSeitenBleibenErhalten() {
        val l = base()
        val a = l.addEntry(l.section("Bei A").id, "Eier")
        later()
        val b = l.addEntry(l.section("Bei A").id, "Käse")
        val m = Merge.lists(a, b)
        assertEquals(listOf("Milch", "Brot", "Eier", "Käse"), m.texts("Bei A"))
        // Erneutes Zusammenführen mit einem schon enthaltenen Stand ändert nichts (kein endloses Hochladen)
        assertEquals(m, Merge.lists(m, a))
    }

    @Test
    fun abhakenAufEinerSeiteUndNeuerEintragAufDerAnderen() {
        val l = base()
        val sa = l.section("Bei A").id
        val a = l.setChecked(sa, l.entry("Milch").id, true)
        later()
        val b = l.addEntry(sa, "Butter")
        val m = Merge.lists(a, b)
        assertTrue(m.entry("Milch").checked)
        assertEquals(listOf("Brot", "Butter", "Milch"), m.texts("Bei A"))
        assertEquals(m.texts("Bei A"), Merge.lists(b, a).texts("Bei A"))
    }

    @Test
    fun neuereAenderungAmSelbenEintragGewinnt() {
        val l = base()
        val sa = l.section("Bei A").id
        val id = l.entry("Brot").id
        val a = l.editEntry(sa, id, "Vollkornbrot")
        later()
        val b = l.setChecked(sa, id, true)
        assertTrue(Merge.lists(a, b).entry("Brot").checked)
        assertTrue(Merge.lists(b, a).entry("Brot").checked)
    }

    @Test
    fun geloeschteEintraegeKommenNichtZurueck() {
        val l = base()
        val sa = l.section("Bei A").id
        val a = l.removeEntry(sa, l.entry("Milch").id)
        val b = l.addEntry(sa, "Eier")
        val m = Merge.lists(b, a)
        assertEquals(listOf("Brot", "Eier"), m.texts("Bei A"))
        // Erledigte entfernen auf einer Seite
        val c = l.setChecked(sa, l.entry("Brot").id, true).clearDone()
        assertFalse(Merge.lists(l, c).sections.flatMap { it.entries }.any { it.text == "Brot" })
    }

    @Test
    fun spaeterGeaenderterEintragUeberlebtLoeschung() {
        val l = base()
        val sa = l.section("Bei A").id
        val id = l.entry("Milch").id
        val a = l.removeEntry(sa, id)
        later()
        val b = l.editEntry(sa, id, "Hafermilch")
        assertEquals("Hafermilch", Merge.lists(a, b).entry("Hafermilch").text)
    }

    @Test
    fun verschobenerEintragLandetInNeuerRubrik() {
        val l = base()
        val a = l.moveEntry(l.section("Bei A").id, l.entry("Milch").id, l.section("Bei B").id)
        val m = Merge.lists(l, a)
        assertEquals("Bei B", m.sectionOf("Milch").name)
        assertEquals(1, m.sections.sumOf { s -> s.entries.count { it.text == "Milch" } })
    }

    @Test
    fun geloeschteRubrikVerschwindet() {
        val l = base()
        val a = l.removeSection(l.section("Bei B").id)
        val b = l.addSection("Bei C")
        val m = Merge.lists(a, b)
        assertEquals(listOf("Bei A", "Bei C"), m.sections.map { it.name })
        assertFalse(m.sections.flatMap { it.entries }.any { it.text == "Nägel" })
    }

    @Test
    fun nameUndNotizNeuereSeiteGewinnt() {
        val n = RList(id = "N", name = "Zettel", type = ListType.NOTE, createdAt = 1, updatedAt = 1)
        val a = n.setNote("Hallo")
        later()
        val b = n.rename("Wichtig").setColor(3)
        later()
        val c = a.setNote("Hallo Welt")
        val m = Merge.lists(Merge.lists(a, b), c)
        assertEquals("Wichtig", m.name)
        assertEquals(3, m.color)
        assertEquals("Hallo Welt", m.note)
    }

    @Test
    fun loeschungDerListeGewinnt() {
        val l = base()
        val a = l.markDeleted()
        val b = l.addEntry(l.section("Bei A").id, "Eier")
        assertTrue(Merge.lists(b, a).deleted)
        assertTrue(Merge.lists(a, b).deleted)
    }

    @Test
    fun alteLoeschmarkierungenWerdenVergessen() {
        val l = base().copy(deletedEntries = mapOf("alt" to 1L, "neu" to clock))
        val m = Merge.lists(l, l.rename("X"), now = Merge.TOMBSTONE_MS + 500_000)
        assertEquals(setOf("neu"), m.deletedEntries.keys)
    }
}
