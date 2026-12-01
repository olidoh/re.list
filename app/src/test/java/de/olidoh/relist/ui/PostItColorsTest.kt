package de.olidoh.relist.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import de.olidoh.relist.data.ListType
import de.olidoh.relist.data.RList
import de.olidoh.relist.data.RelistJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostItColorsTest {

    @Test
    fun bisherigeFarbenBleibenAnIhrerPosition() {
        // Gespeicherte Zettel (auch geteilte) verweisen nur auf die Position
        val alt = listOf(0xFFFFF59D, 0xFFC5E1A5, 0xFF90CAF9, 0xFFF8BBD0, 0xFFFFCC80, 0xFFE1BEE7)
        alt.forEachIndexed { i, argb -> assertEquals(Color(argb), PostItColors[i]) }
    }

    @Test
    fun auswahlEnthaeltJedeFarbeGenauEinmal() {
        assertEquals(PostItColors.indices.toList(), PostItPickerOrder.sorted())
        assertEquals(PostItColors.size, PostItColorNames.size)
    }

    @Test
    fun schriftIstAufJederFarbeGutLesbar() {
        val text = PostItText.luminance()
        PostItColors.forEachIndexed { i, c ->
            val kontrast = (c.luminance() + 0.05f) / (text + 0.05f)
            assertTrue("${PostItColorNames[i]}: Kontrast $kontrast", kontrast >= 6.5f)
        }
    }

    @Test
    fun unbekannteFarbeFaelltAufGueltigeZurueck() {
        assertEquals(PostItColors[0], postItColor(PostItColors.size))
        assertEquals(PostItColors[1], postItColor(PostItColors.size + 1))
    }

    @Test
    fun vorgabefarbenSindKeineEigenenFarben() {
        PostItColors.indices.forEach { assertFalse(isCustomPostItColor(it)) }
    }

    @Test
    fun eigeneFarbeBleibtErhalten() {
        val dunkelblau = Color(0xFF123456)
        val wert = customPostItColorValue(dunkelblau)
        assertTrue(isCustomPostItColor(wert))
        assertEquals(dunkelblau, postItColor(wert))
        // auch über JSON (Synchronisierung) unverändert
        val list = RList(name = "Zettel", type = ListType.NOTE, color = wert)
        val zurueck = RelistJson.decodeFromString(RList.serializer(), RelistJson.encodeToString(RList.serializer(), list))
        assertEquals(dunkelblau, postItColor(zurueck.color))
    }

    @Test
    fun hexWirdGelesenUndGeschrieben() {
        assertEquals(Color(0xFFFFF59D), parseHexColor("#FFF59D"))
        assertEquals(Color(0xFFFFF59D), parseHexColor("fff59d"))
        assertEquals(Color(0xFFAABBCC), parseHexColor("#abc"))
        assertNull(parseHexColor("#12345"))
        assertNull(parseHexColor("#GGGGGG"))
        assertNull(parseHexColor(""))
        assertEquals("#123456", Color(0xFF123456).toHex())
    }

    @Test
    fun hsvHinUndZurueck() {
        listOf(0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFF123456, 0xFFFFF59D, 0xFF000000, 0xFFFFFFFF).forEach { argb ->
            val c = Color(argb)
            val hsv = c.toHsv()
            assertEquals(c.toHex(), Color.hsv(hsv[0], hsv[1], hsv[2]).toHex())
        }
    }

    @Test
    fun schriftWirdAufDunklenFarbenHell() {
        assertEquals(PostItTextLight, postItInk(Color(0xFF123456)))
        assertEquals(PostItTextLight, postItInk(Color.Black))
        assertEquals(PostItText, postItInk(Color.White))
        PostItColors.forEach { assertEquals(PostItText, postItInk(it)) }
        // Auch bei mittleren Tönen wird die besser lesbare der beiden Schriften genommen
        listOf(0xFF808080, 0xFF777777, 0xFFFF0000, 0xFF00AA00, 0xFF0066FF).forEach { argb ->
            val c = Color(argb)
            assertTrue(contrastRatio(c, postItInk(c)) >= 3.5f)
        }
    }
}
