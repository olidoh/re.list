package de.olidoh.relist.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Freie Farbwahl für einen Notizzettel: Farbfeld (Sättigung/Helligkeit), Farbton-Leiste
 * und HEX-Eingabe. Beide Wege bleiben gekoppelt.
 */
@Composable
fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
    val start = remember { initial.toHsv() }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    var hexText by remember { mutableStateOf(initial.toHex()) }

    val current = Color.hsv(hue, sat, value)
    val parsed = parseHexColor(hexText)

    fun fromPicker(h: Float = hue, s: Float = sat, v: Float = value) {
        hue = h; sat = s; value = v
        hexText = Color.hsv(h, s, v).toHex()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eigene Farbe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Farbfeld: links weiß, rechts voller Farbton, nach unten dunkler
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.4f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        .semantics { contentDescription = "Farbfeld für Sättigung und Helligkeit" }
                        .pointerInput(Unit) {
                            fun update(p: Offset) {
                                fromPicker(
                                    s = (p.x / size.width).coerceIn(0f, 1f),
                                    v = 1f - (p.y / size.height).coerceIn(0f, 1f),
                                )
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                update(down.position)
                                drag(down.id) { update(it.position); it.consume() }
                            }
                        },
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val c = Offset(sat * size.width, (1f - value) * size.height)
                        drawCircle(Color.White, radius = 11.dp.toPx(), center = c, style = Stroke(3.dp.toPx()))
                        drawCircle(Color.Black.copy(alpha = 0.4f), radius = 13.dp.toPx(), center = c, style = Stroke(1.dp.toPx()))
                    }
                }

                // Farbton-Leiste
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(HueStops))
                        .semantics { contentDescription = "Farbton" }
                        .pointerInput(Unit) {
                            fun update(p: Offset) = fromPicker(h = (p.x / size.width).coerceIn(0f, 1f) * 359.9f)
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                update(down.position)
                                drag(down.id) { update(it.position); it.consume() }
                            }
                        },
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val x = (hue / 360f) * size.width
                        drawCircle(Color.White, radius = size.height / 2 - 2.dp.toPx(), center = Offset(x.coerceIn(size.height / 2, size.width - size.height / 2), size.height / 2), style = Stroke(3.dp.toPx()))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { input ->
                            hexText = input.take(7)
                            parseHexColor(hexText)?.toHsv()?.let { hue = it[0]; sat = it[1]; value = it[2] }
                        },
                        label = { Text("HEX-Code") },
                        isError = parsed == null,
                        supportingText = { if (parsed == null) Text("z. B. #FFF59D") },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { parsed?.let(onPick) }),
                        modifier = Modifier.weight(1f),
                    )
                    // Vorschau mit der Schriftfarbe, die der Zettel bekommt
                    val preview = parsed ?: current
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(preview)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Abc", color = postItInk(preview), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onPick) }, enabled = parsed != null) { Text("Übernehmen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

private val HueStops = listOf(0f, 60f, 120f, 180f, 240f, 300f, 359.9f).map { Color.hsv(it, 1f, 1f) }
