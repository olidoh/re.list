package de.olidoh.relist.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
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
        assertEquals(PostItColors.last(), postItColor(-1))
    }
}
