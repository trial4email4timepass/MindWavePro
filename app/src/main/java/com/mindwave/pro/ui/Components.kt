@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindwave.pro.ui.theme.Blue
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.SurfaceColor
import com.mindwave.pro.ui.theme.SurfaceHigh
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Visible focus ring for Android TV remote (D-pad) navigation. */
fun Modifier.focusRing(shape: Shape = RoundedCornerShape(16.dp)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.hasFocus || it.isFocused }
        .then(if (focused) Modifier.border(3.dp, Cyan, shape) else Modifier)
}

@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.focusRing(RoundedCornerShape(50))) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextMain)
                }
            } else Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = TextDim)
            }
        }
        val mod = Modifier.fillMaxSize().padding(horizontal = 16.dp)
        Column(
            modifier = if (scroll) mod.verticalScroll(rememberScrollState()) else mod,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
            if (scroll) Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text.uppercase(), fontSize = 13.sp, letterSpacing = 1.5.sp, color = Cyan,
        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
}

@Composable
fun InfoCard(modifier: Modifier = Modifier, color: Color = SurfaceColor, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun NavTile(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 96.dp).focusRing(RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceColor)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(10.dp, 48.dp).background(
                    Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.3f))),
                    RoundedCornerShape(6.dp)
                )
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
                Text(subtitle, fontSize = 12.sp, color = TextDim, lineHeight = 15.sp)
            }
        }
    }
}

@Composable
fun ChipButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    if (selected) {
        Button(onClick = onClick, shape = shape, modifier = modifier.focusRing(shape),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { Text(text) }
    } else {
        OutlinedButton(onClick = onClick, shape = shape, modifier = modifier.focusRing(shape),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) { Text(text, color = TextMain) }
    }
}

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Blue
) {
    val shape = RoundedCornerShape(16.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        modifier = modifier.heightIn(min = 56.dp).focusRing(shape)
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Slider with − / + buttons so it can be adjusted with a TV remote. */
@Composable
fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onChange: (Float) -> Unit,
    enabled: Boolean = true
) {
    fun snap(v: Float): Float {
        val s = (v / step).roundToInt() * step
        return s.coerceIn(range.start, range.endInclusive)
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = TextDim, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallStepButton("−", enabled) { onChange(snap(value - step)) }
            Slider(
                value = value,
                onValueChange = { onChange(snap(it)) },
                valueRange = range,
                enabled = enabled,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
            )
            SmallStepButton("+", enabled) { onChange(snap(value + step)) }
        }
    }
}

@Composable
private fun SmallStepButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    OutlinedButton(
        onClick = onClick, enabled = enabled, shape = shape,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(44.dp).focusRing(shape)
    ) { Text(text, fontSize = 20.sp, color = TextMain) }
}

@Composable
fun Disclaimer(text: String) {
    Text(text, color = TextDim, fontSize = 12.sp, lineHeight = 16.sp)
}

@Composable
fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceHigh)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Text(label, fontSize = 12.sp, color = TextDim)
        }
    }
}

/** Animated waveform: calm when idle, livelier (and modulated by the beat) when playing. */
@Composable
fun WaveformView(playing: Boolean, beatHz: Double, modifier: Modifier = Modifier, height: Dp = 90.dp) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (playing) 1600 else 4000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val amp = if (playing) 1f else 0.25f
    val beatFactor = (beatHz.coerceIn(0.5, 40.0) / 10.0).toFloat()
    Canvas(modifier.fillMaxWidth().height(height)) {
        val w = size.width
        val h = size.height
        val mid = h / 2
        val colors = listOf(Blue, Purple, Cyan)
        for (layer in 0..2) {
            val path = Path()
            val steps = 120
            for (i in 0..steps) {
                val x = w * i / steps
                val t = i.toFloat() / steps
                val env = 0.55f + 0.45f * sin(t * PI.toFloat() * 2f * beatFactor + phase * (layer + 1))
                val y = mid + sin(t * 14f + phase * (layer + 1) + layer) * (h * 0.38f) * amp * env * (1f - layer * 0.25f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, colors[layer].copy(alpha = 0.9f - layer * 0.25f),
                style = Stroke(width = (4 - layer).dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun LineChart(values: List<Float>, modifier: Modifier = Modifier, maxValue: Float = 100f, color: Color = Cyan) {
    Canvas(modifier.fillMaxWidth().height(150.dp)) {
        val w = size.width
        val h = size.height
        for (g in 0..4) {
            val y = h * g / 4
            drawLine(SurfaceHigh, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        if (values.isEmpty()) return@Canvas
        val top = max(maxValue, values.maxOrNull() ?: maxValue)
        val stepX = if (values.size > 1) w / (values.size - 1) else 0f
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = if (values.size == 1) w / 2 else i * stepX
            val y = h - (v / top) * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        values.forEachIndexed { i, v ->
            val x = if (values.size == 1) w / 2 else i * stepX
            drawCircle(Purple, radius = 4.dp.toPx(), center = Offset(x, h - (v / top) * h))
        }
    }
}

@Composable
fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier) {
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (values.isEmpty()) return@Canvas
            val top = max(1f, values.maxOrNull() ?: 1f)
            val slot = size.width / values.size
            values.forEachIndexed { i, v ->
                val bh = (v / top) * size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Purple, Blue)),
                    topLeft = Offset(i * slot + slot * 0.2f, size.height - bh),
                    size = androidx.compose.ui.geometry.Size(slot * 0.6f, max(bh, 2f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(it, color = TextDim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = Cyan) {
    Box(modifier.fillMaxWidth().height(8.dp).background(SurfaceHigh, RoundedCornerShape(4.dp))) {
        Box(
            Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(8.dp)
                .background(color, RoundedCornerShape(4.dp))
        )
    }
}

fun formatTime(sec: Int): String = "%d:%02d".format(sec / 60, sec % 60)

@Composable
fun ResponsiveRow(minItemWidth: Dp = 160.dp, content: @Composable () -> Unit) {
    // Simple flow-style wrapping for chips and tiles.
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().widthIn(min = minItemWidth)
    ) { content() }
}
