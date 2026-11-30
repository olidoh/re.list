package de.olidoh.relist.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListOpsTest {
    private fun shopping() = RList(name = "Einkauf", type = ListType.SHOPPING)

    private fun RList.texts(sectionIndex: Int = 0): List<String> =
        sections[sectionIndex].let { s -> (s.open + s.done).map { it.text } }

    @Test
    fun neueEinkaufslisteHatEineStandardRubrik() {
        val list = shopping()
        assertEquals(1, list.sections.size)
        assertEquals("", list.sections[0].name)
    }

    @Test
    fun ersteRubrikBenenntDieLeereStandardRubrikUm() {
        val list = shopping().addSection("Einkaufen bei A")
        assertEquals(listOf("Einkaufen bei A"), list.sections.map { it.name })
        val two = list.addSection("Einkaufen bei B")
        assertEquals(listOf("Einkaufen bei A", "Einkaufen bei B"), two.sections.map { it.name })
    }

    @Test
    fun abgehakteEintraegeWandernDurchgestrichenAnsEnde() {
        var list = shopping()
        val s = list.sections[0].id
        list = list.addEntry(s, "Milch").addEntry(s, "Brot").addEntry(s, "Eier")
        val milch = list.sections[0].entries.first { it.text == "Milch" }.id
        list = list.setChecked(s, milch, true)
        assertEquals(listOf("Brot", "Eier", "Milch"), list.texts())
        assertTrue(list.sections[0].done.single().checked)
        assertEquals(1, list.doneCount)
        assertEquals(2, list.openCount)
    }

    @Test
    fun zuletztAbgehaktSteht_ganzUnten() {
        var list = shopping()
        val s = list.sections[0].id
        list = list.addEntry(s, "A").addEntry(s, "B").addEntry(s, "C")
        val ids = list.sections[0].entries.associate { it.text to it.id }
        list = list.setChecked(s, ids.getValue("B"), true)
        Thread.sleep(2)
        list = list.setChecked(s, ids.getValue("A"), true)
        assertEquals(listOf("C", "B", "A"), list.texts())
    }

    @Test
    fun wiederOeffnenStelltAltenPlatzHer() {
        var list = shopping()
        val s = list.sections[0].id
        list = list.addEntry(s, "A").addEntry(s, "B").addEntry(s, "C")
        val a = list.sections[0].entries.first().id
        list = list.setChecked(s, a, true).setChecked(s, a, false)
        assertEquals(listOf("A", "B", "C"), list.texts())
    }

    @Test
    fun gleicherTextOeffnetErledigtenEintragWieder() {
        var list = shopping()
        val s = list.sections[0].id
        list = list.addEntry(s, "Milch").addEntry(s, "Brot")
        val milch = list.sections[0].entries.first().id
        list = list.setChecked(s, milch, true).addEntry(s, "milch")
        assertEquals(2, list.sections[0].entries.size)
        assertEquals(listOf("Brot", "milch"), list.texts())
        assertFalse(list.sections[0].entries.any { it.checked })
        // Ein schon offener gleicher Eintrag wird nicht doppelt angelegt
        assertEquals(2, list.addEntry(s, "Brot").sections[0].entries.size)
    }

    @Test
    fun erledigteEntfernen() {
        var list = shopping().addSection("A").addSection("B")
        val (a, b) = list.sections.map { it.id }
        list = list.addEntry(a, "1").addEntry(b, "2")
        list = list.setChecked(a, list.sections[0].entries[0].id, true)
            .setChecked(b, list.sections[1].entries[0].id, true)
        assertEquals(0, list.clearDone(a).sections[0].entries.size)
        assertEquals(1, list.clearDone(a).sections[1].entries.size)
        assertEquals(0, list.clearDone().doneCount)
    }

    @Test
    fun eintragInAndereRubrikVerschieben() {
        var list = shopping().addSection("A").addSection("B")
        val (a, b) = list.sections.map { it.id }
        list = list.addEntry(a, "Käse")
        val id = list.sections[0].entries[0].id
        list = list.moveEntry(a, id, b)
        assertTrue(list.sections[0].entries.isEmpty())
        assertEquals("Käse", list.sections[1].entries.single().text)
    }

    @Test
    fun rubrikenVerschiebenUndLoeschen() {
        var list = shopping().addSection("A").addSection("B").addSection("C")
        val c = list.sections[2].id
        list = list.moveSection(c, -1)
        assertEquals(listOf("A", "C", "B"), list.sections.map { it.name })
        assertEquals(list, list.moveSection(list.sections[0].id, -1))
        list.sections.forEach { list = list.removeSection(it.id) }
        assertEquals(1, list.sections.size)
    }

    @Test
    fun jsonHinUndZurueck() {
        var list = shopping().addSection("A")
        list = list.addEntry(list.sections[0].id, "Milch")
        val json = RelistJson.encodeToString(RList.serializer(), list)
        assertEquals(list, RelistJson.decodeFromString(RList.serializer(), json))
        val note = RelistJson.decodeFromString(RList.serializer(), """{"id":"x","name":"Zettel","type":"NOTE","note":"Hallo","neu":1}""")
        assertEquals("Hallo", note.note)
        assertTrue(note.sections.isEmpty())
    }
}
