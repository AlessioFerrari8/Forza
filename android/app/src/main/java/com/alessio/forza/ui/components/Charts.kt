package com.alessio.forza.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.LocalReducedMotion
import com.alessio.forza.ui.theme.NumberStyle

@Composable
private fun animatedFraction(target: Float): Float {
    val reduced = LocalReducedMotion.current
    val v by animateFloatAsState(target, if (reduced) tween(0) else tween(700), label = "frac")
    return v
}

// Progress ring (macros / kcal). Past 100% the ring stays full and turns [overColor]
@Composable
fun Ring(fraction: Float, color: Color, modifier: Modifier, stroke: Dp = 10.dp, overColor: Color = MaterialTheme.colorScheme.error, content: @Composable () -> Unit = {}) {
    val track = LocalForzaColors.current.track
    val f = animatedFraction(fraction.coerceIn(0f, 1f))
    val over = fraction > 1.001f
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val sz = Size(size.minDimension - w, size.minDimension - w)
            val tl = Offset((size.width - sz.width) / 2, (size.height - sz.height) / 2)
            drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w))
            drawArc(if (over) overColor else color, -90f, 360f * f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Butt))
        }
        content()
    }
}

// Filled horizontal bar, with ticks every 25% (like the marks on a barbell)
@Composable
fun MeterBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val track = LocalForzaColors.current.track
    val bg = MaterialTheme.colorScheme.surfaceContainer
    val f = animatedFraction(fraction.coerceIn(0f, 1f))
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawRect(track)
        drawRect(color, size = Size(size.width * f, size.height))
        for (i in 1..3) {
            val x = size.width * i / 4f
            drawLine(bg, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
        }
    }
}

data class ChartPoint(val x: Float, val y: Float, val label: String)

// Simple line with area: min/max on the y axis, first and last label on the x axis.
// [description] is read by screen readers (a text summary of the chart)
@Composable
fun LineChart(points: List<ChartPoint>, description: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, formatY: (Float) -> String = { "%.1f.".format(it) },) {
    if (points.isEmpty()) return
    val muted = LocalForzaColors.current.muted
    val grid = MaterialTheme.colorScheme.outlineVariant
    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val pad = if (maxY - minY < 1e-3f) 1f else (maxY - minY) * 0.12f
    val lo = minY - pad
    val hi = maxY + pad
    val minX = points.minOf { it.x }
    val maxX = points.maxOf { it.x }
    Column(modifier.semantics { contentDescription = description }) {
        Row {
           Column(Modifier.height(180.dp).width(48.dp), verticalArrangement = Arrangement.SpaceBetween) {
               Text(formatY(maxY), style = MaterialTheme.typography.labelSmall, color = muted)
               Text(formatY(minY), style = MaterialTheme.typography.labelSmall, color = muted)
           }
            Canvas(Modifier.weight(1f).height(180.dp).padding(vertical = 6.dp)) {
                fun px(x: Float) = if (maxX - minX < 1e-6f) size.width / 2 else (x - minX) / (maxX - minX) * size.width
                fun py(y: Float) = size.height - (y - lo) / (hi - lo) * size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f))
                for (i in 0..3) {
                    val y = size.height * i / 3f
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
                }
                val line = Path()
                points.forEachIndexed { i, p ->
                    if (i == 0) line.moveTo(px(p.x), py(p.y)) else line.lineTo(px(p.x), py(p.y))
                }
                if (points.size > 1) {
                    val area = Path().apply {
                        addPath(line)
                        lineTo(px(points.last().x), size.height)
                        lineTo(px(points.first().x), size.height)
                        close()
                    }
                    drawPath(area, color.copy(alpha = 0.08f))
                    drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                }
                points.forEach { p -> drawCircle(color, 4.dp.toPx(), Offset(px(p.x), py(p.y))) }
                val last = points.last()
                drawCircle(Color.White, 2.dp.toPx(), Offset(px(last.x), py(last.y)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 48.dp)) {
            Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.weight(1f))
            if (points.size > 1) {
                Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = muted, textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f))
            }
        }
    }
}

// Labelled horizontal bars (volume per muscle group)
@Composable
fun HBarChart(rows: List<Pair<String, Int>>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val max = (rows.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val track = LocalForzaColors.current.track
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { (label, v) ->
            val f = animatedFraction(v / max.toFloat())
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(110.dp), maxLines = 1)
                Canvas(Modifier.weight(1f).height(12.dp)) {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(track, cornerRadius = r)
                    if (f > 0f) drawRoundRect(color, size = Size(size.width * f, size.height), cornerRadius = r)
                }
                Spacer(Modifier.width(10.dp))
                Text(v.toString(), style = NumberStyle, modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
            }
        }
    }
}

// Small colored square for legends
@Composable
fun LegendDot(color: Color) {
    Canvas(Modifier.size(10.dp)) { drawRect(color) }
}