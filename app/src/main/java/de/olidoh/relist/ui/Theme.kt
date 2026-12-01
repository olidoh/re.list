@file:OptIn(ExperimentalMaterial3Api::class)

package de.olidoh.relist.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** Markenfarbe wie in PassMo, modplayer und PicTresor, in Hell und Dunkel gleich. */
val BrandRed = Color(0xFF960019)

private val LightColors = lightColorScheme(
    primary = Color(0xFF960019),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD7),
    onPrimaryContainer = Color(0xFF410006),
    secondary = Color(0xFF775653),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDAD7),
    onSecondaryContainer = Color(0xFF2C1513),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF231918),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF231918),
    surfaceVariant = Color(0xFFF0DEDC),
    onSurfaceVariant = Color(0xFF534341),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF0EE),
    surfaceContainer = Color(0xFFFCEAE8),
    surfaceContainerHigh = Color(0xFFF6E4E2),
    surfaceContainerHighest = Color(0xFFF0DEDC),
    outline = Color(0xFF857371),
    outlineVariant = Color(0xFFD8C2BF),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB3AD),
    onPrimary = Color(0xFF680010),
    primaryContainer = Color(0xFF5C0010),
    onPrimaryContainer = Color(0xFFFFDAD7),
    secondary = Color(0xFFE7BDB8),
    onSecondary = Color(0xFF442926),
    secondaryContainer = Color(0xFF5D3F3C),
    onSecondaryContainer = Color(0xFFFFDAD7),
    background = Color(0xFF1A1110),
    onBackground = Color(0xFFF1DEDC),
    surface = Color(0xFF1A1110),
    onSurface = Color(0xFFF1DEDC),
    surfaceVariant = Color(0xFF3D3231),
    onSurfaceVariant = Color(0xFFD8C2BF),
    surfaceContainerLowest = Color(0xFF140C0B),
    surfaceContainerLow = Color(0xFF231918),
    surfaceContainer = Color(0xFF271D1C),
    surfaceContainerHigh = Color(0xFF322827),
    surfaceContainerHighest = Color(0xFF3D3231),
    outline = Color(0xFFA08C8A),
    outlineVariant = Color(0xFF534341),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/** Farbschema wie modplayer und PicTresor: folgt dem System (hell/dunkel). */
@Composable
fun RelistTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, shapes = AppShapes, content = content)
}

/** Titelleiste wie in PassMo, modplayer und PicTresor: immer weinrot mit weißer Schrift und weißen Symbolen. */
@Composable
fun RelistTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = title,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = BrandRed,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
        ),
    )
}

/**
 * Farben der Notizzettel. Gespeichert (und über OneDrive geteilt) wird nur die Position in dieser Liste,
 * deshalb neue Farben immer nur hinten anhängen und nie umsortieren. Alle Vorgabefarben sind hell genug,
 * dass die dunkle Schrift [PostItText] auch im dunklen Design gut lesbar bleibt.
 */
val PostItColors = listOf(
    Color(0xFFFFF59D), // 0 Gelb
    Color(0xFFC5E1A5), // 1 Grün
    Color(0xFF90CAF9), // 2 Blau
    Color(0xFFF8BBD0), // 3 Rosa
    Color(0xFFFFCC80), // 4 Orange
    Color(0xFFE1BEE7), // 5 Lila
    Color(0xFFFFE082), // 6 Gold
    Color(0xFFE6EE9C), // 7 Limette
    Color(0xFFB2DFDB), // 8 Mint
    Color(0xFF80DEEA), // 9 Türkis
    Color(0xFFB3E5FC), // 10 Himmelblau
    Color(0xFFC5CAE9), // 11 Lavendel
    Color(0xFFFFCCBC), // 12 Pfirsich
    Color(0xFFFFAB91), // 13 Koralle
    Color(0xFFEF9A9A), // 14 Hellrot
    Color(0xFFD7CCC8), // 15 Sand
    Color(0xFFE0E0E0), // 16 Grau
    Color(0xFFFAFAFA), // 17 Weiß
)

/** Namen der Farben, für Bedienungshilfen (TalkBack). Gleiche Reihenfolge wie [PostItColors]. */
val PostItColorNames = listOf(
    "Gelb", "Grün", "Blau", "Rosa", "Orange", "Lila", "Gold", "Limette", "Mint",
    "Türkis", "Himmelblau", "Lavendel", "Pfirsich", "Koralle", "Hellrot", "Sand", "Grau", "Weiß",
)

/** Reihenfolge in der Farbauswahl: nach Farbton sortiert, unabhängig von der gespeicherten Position. */
val PostItPickerOrder = listOf(17, 16, 15, 0, 6, 4, 12, 13, 14, 3, 5, 11, 2, 10, 9, 8, 1, 7)

val PostItText = Color(0xFF2B2416)

/** Helle Schrift für selbst gewählte dunkle Zettelfarben. */
val PostItTextLight = Color(0xFFFFFBF2)

/**
 * Gespeicherter Farbwert eines Zettels: 0 bis [PostItColors].size - 1 ist eine Vorgabefarbe,
 * ein Wert mit vollem Alphakanal (0xFFRRGGBB, als Int negativ) ist eine frei gewählte Farbe.
 * So bleibt das Feld ein einfacher Int und alte Zettel behalten ihre Farbe.
 */
fun isCustomPostItColor(value: Int): Boolean = (value ushr 24) == 0xFF

/** Speicherwert für eine frei gewählte Farbe (immer deckend). */
fun customPostItColorValue(color: Color): Int = color.toArgb() or (0xFF shl 24)

fun postItColor(value: Int): Color =
    if (isCustomPostItColor(value)) Color(value) else PostItColors[value.mod(PostItColors.size)]

/** Kontrast nach WCAG zwischen zwei Farben (1 bis 21). */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return if (la > lb) la / lb else lb / la
}

/** Schriftfarbe für einen Zettel: dunkel, solange das gut lesbar ist, sonst hell. */
fun postItInk(paper: Color): Color =
    if (contrastRatio(paper, PostItText) >= contrastRatio(paper, PostItTextLight)) PostItText else PostItTextLight

/** HEX-Code „#RRGGBB“ einer Farbe. */
fun Color.toHex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

/** Liest „#RRGGBB“, „RRGGBB“, „#RGB“ oder „RGB“ (Groß/Klein egal). Null bei ungültiger Eingabe. */
fun parseHexColor(input: String): Color? {
    var hex = input.trim().removePrefix("#")
    if (hex.length == 3) hex = hex.map { "$it$it" }.joinToString("")
    if (hex.length != 6 || hex.any { it !in "0123456789abcdefABCDEF" }) return null
    return Color(0xFF000000L or hex.toLong(16))
}

/** Farbton (0 bis 360), Sättigung und Helligkeit (0 bis 1) einer Farbe. */
fun Color.toHsv(): FloatArray {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val d = max - min
    val h = when {
        d == 0f -> 0f
        max == red -> 60f * (((green - blue) / d).mod(6f))
        max == green -> 60f * (((blue - red) / d) + 2f)
        else -> 60f * (((red - green) / d) + 4f)
    }
    val s = if (max == 0f) 0f else d / max
    return floatArrayOf(h, s, max)
}
