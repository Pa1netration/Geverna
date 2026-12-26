package com.geverna.presentation.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.NumberFormat

@Composable
internal fun ChatVisualView(chart: ChatVisual) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, Color(0xFF168D88), Color(0xFFCE8137), Color(0xFF567FC1), Color(0xFFAD68B3), Color(0xFFB54A52), Color(0xFF789638), Color(0xFF477B9A), Color(0xFFB39B33), Color(0xFF955E42), Color(0xFF7971A2))
    val axis = MaterialTheme.colorScheme.onSurfaceVariant
    val format = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 8 }
    val min = minOf(0.0, chart.points.minOf { it.second })
    val max = maxOf(0.0, chart.points.maxOf { it.second })
    val range = (max - min).takeIf { it > 0 } ?: 1.0
    val total = chart.points.sumOf { it.second }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(chart.title, style = MaterialTheme.typography.titleMedium)
        if (chart.unit.isNotBlank()) Text(chart.unit, style = MaterialTheme.typography.labelMedium)
        if (chart.type == "pie" || chart.type == "line") {
            Canvas(Modifier.fillMaxWidth().height(180.dp)) {
                if (chart.type == "pie") {
                    val diameter = minOf(size.width, size.height)
                    var angle = -90f
                    chart.points.forEachIndexed { i, point ->
                        val sweep = (point.second / total * 360).toFloat()
                        drawArc(colors[i % colors.size], angle, sweep, true,
                            topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2),
                            size = androidx.compose.ui.geometry.Size(diameter, diameter))
                        angle += sweep
                    }
                } else {
                    val inset = 10.dp.toPx().coerceAtMost(size.width / 4)
                    val h = (size.height - inset * 2).coerceAtLeast(1f)
                    val w = (size.width - inset * 2).coerceAtLeast(1f)
                    fun point(i: Int): Offset = Offset(inset + w * i / (chart.points.size - 1), inset + h * ((max - chart.points[i].second) / range).toFloat())
                    val zero = inset + h * (max / range).toFloat()
                    drawLine(axis, Offset(inset, zero), Offset(inset + w, zero), strokeWidth = 1.dp.toPx())
                    for (i in 1 until chart.points.size) drawLine(colors[0], point(i - 1), point(i), strokeWidth = 2.dp.toPx())
                    for (i in chart.points.indices) drawCircle(colors[0], radius = 4.dp.toPx(), center = point(i))
                }
            }
        }
        chart.points.forEachIndexed { index, (label, value) ->
            val color = colors[index % colors.size]
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chart.type == "pie") Box(Modifier.padding(top = 4.dp).size(12.dp).background(color, RoundedCornerShape(3.dp)))
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(format.format(value) + if (chart.type == "pie") " (${format.format(value / total * 100)}%)" else "", style = if (chart.type == "stats") MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
            }
            if (chart.type == "bar") Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                val zero = ((-min) / range * size.width).toFloat()
                val end = ((value - min) / range * size.width).toFloat()
                drawRect(color, topLeft = Offset(minOf(zero, end), 0f), size = androidx.compose.ui.geometry.Size(kotlin.math.abs(end - zero), size.height))
                drawLine(axis, Offset(zero, 0f), Offset(zero, size.height), strokeWidth = 1.dp.toPx())
            }
        }
    }
}
