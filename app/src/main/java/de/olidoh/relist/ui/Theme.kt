@file:OptIn(ExperimentalMaterial3Api::class)

package de.olidoh.relist.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
 * deshalb neue Farben immer nur hinten anhängen und nie umsortieren. Alle Farben sind hell genug,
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

fun postItColor(index: Int): Color = PostItColors[index.mod(PostItColors.size)]
