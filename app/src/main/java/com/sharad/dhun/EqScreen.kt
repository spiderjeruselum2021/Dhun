package com.sharad.dhun

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun Fader(label: String, spoken: String, value: Float, active: Boolean, height: Dp, modifier: Modifier, set: (Float) -> Unit) {
    val c = MaterialTheme.colorScheme
    val change by rememberUpdatedState(set)
    fun at(y: Float, h: Int): Float {
        val v = (0.5f - y / h) * 2 * EQ_RANGE * 1.12f
        return (if (abs(v) < 0.7f) 0f else (v * 2).roundToInt() / 2f).coerceIn(-EQ_RANGE, EQ_RANGE)
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().height(height)
                .semantics { contentDescription = "$spoken, $value decibels"; progressBarRangeInfo = ProgressBarRangeInfo(value, -EQ_RANGE..EQ_RANGE); setProgress { change(it.coerceIn(-EQ_RANGE, EQ_RANGE)); true } }
                .pointerInput(Unit) { detectTapGestures { change(at(it.y, size.height)) } }
                .pointerInput(Unit) { detectVerticalDragGestures { p, _ -> p.consume(); change(at(p.position.y, size.height)) } }
        ) {
            val x = size.width / 2
            val y = size.height * (0.5f - value / (2 * EQ_RANGE * 1.12f))
            val w = 5.dp.toPx()
            val ink = if (active) c.primary else c.outline
            drawRoundRect(c.outlineVariant, Offset(x - w / 2, 0f), Size(w, size.height), CornerRadius(w / 2))
            drawRect(ink, Offset(x - w / 2, minOf(y, size.height / 2)), Size(w, abs(y - size.height / 2)))
            val kw = minOf(size.width * 0.8f, 24.dp.toPx())
            val kh = 11.dp.toPx()
            drawRoundRect(ink, Offset(x - kw / 2, y - kh / 2), Size(kw, kh), CornerRadius(3.dp.toPx()))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
    }
}

/** Preamp and ten bands, low notes on the left. Moving anything turns the equaliser on. */
@Composable
fun EqFaders(height: Dp, modifier: Modifier = Modifier) {
    val e = Shared.eq
    Row(modifier.fillMaxWidth()) {
        Fader("Pre", "Overall level", e.preamp, e.on, height, Modifier.weight(1.1f)) { Shared.changeEq(Shared.eq.copy(on = true, name = "Custom", preamp = it)) }
        EQ_BANDS.forEachIndexed { i, f ->
            Fader(if (f < 1000) "$f" else "${f / 1000}k", if (f < 1000) "$f hertz" else "${f / 1000} kilohertz", e.gains[i], e.on, height, Modifier.weight(1f)) { v ->
                val now = Shared.eq
                Shared.changeEq(now.copy(on = true, name = "Custom", gains = now.gains.mapIndexed { k, g -> if (k == i) v else g }))
            }
        }
    }
}

@Composable
fun EqSheet(close: () -> Unit) {
    val e = Shared.eq
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Row(Modifier.fillMaxWidth().clickable { Shared.changeEq(e.copy(on = !e.on)) }, verticalAlignment = Alignment.CenterVertically) {
                Text("Equaliser", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                Switch(e.on, { Shared.changeEq(e.copy(on = it)) })
            }
            Text("Low notes are on the left, high notes on the right. Changes are heard after a moment.", Modifier.padding(top = 4.dp, bottom = 18.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            EqFaders(210.dp)
            Text("Presets", Modifier.padding(top = 18.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Eq.presets.forEach { p -> FilterChip(e.on && e.name == p.name, { Shared.changeEq(p) }, { Text(p.name) }) }
            }
        }
    }
}
