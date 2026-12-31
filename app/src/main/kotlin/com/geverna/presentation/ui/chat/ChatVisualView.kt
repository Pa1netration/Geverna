package com.geverna.presentation.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import java.text.NumberFormat

@Composable
internal fun ChatVisualView(chart: ChatVisual) {
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, Color(0xFF168D88), Color(0xFFCE8137), Color(0xFF567FC1), Color(0xFFAD68B3), Color(0xFFB54A52), Color(0xFF789638), Color(0xFF477B9A), Color(0xFFB39B33), Color(0xFF955E42), Color(0xFF7971A2))
    val axis = MaterialTheme.colorScheme.onSurfaceVariant
    val format = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 8 }
    val selectedValues = chart.points.map { it.second } + chart.secondary
    var selected by remember(chart) { mutableStateOf(-1) }
    val min = minOf(0.0, selectedValues.min())
    val max = maxOf(0.0, selectedValues.max())
    val range = (max - min).takeIf { it > 0 } ?: 1.0
    val total = chart.points.sumOf { it.second }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(chart.title, style = MaterialTheme.typography.titleMedium)
        if (chart.unit.isNotBlank()) Text(chart.unit, style = MaterialTheme.typography.labelMedium)
        if (chart.type in setOf("pie", "donut", "line", "area", "scatter", "radar", "multi-line", "xy-line")) {
            Canvas(Modifier.fillMaxWidth().height(180.dp)) {
                if (chart.type in setOf("pie", "donut")) {
                    val donut = chart.type == "donut"
                    val thickness = minOf(size.width, size.height) * .23f
                    val diameter = minOf(size.width, size.height) - if (donut) thickness else 0f
                    var angle = -90f
                    chart.points.forEachIndexed { i, point ->
                        val sweep = (point.second / total * 360).toFloat()
                        drawArc(colors[i % colors.size], angle, sweep, !donut,
                            topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2),
                            size = androidx.compose.ui.geometry.Size(diameter, diameter),
                            style = if (donut) Stroke(thickness) else androidx.compose.ui.graphics.drawscope.Fill)
                        angle += sweep
                    }
                } else if (chart.type == "radar") {
                    val radius = minOf(size.width, size.height) * .43f
                    fun vertex(i: Int, fraction: Double): Offset {
                        val angle = 2 * Math.PI * i / chart.points.size - Math.PI / 2
                        return Offset(center.x + (kotlin.math.cos(angle) * radius * fraction).toFloat(), center.y + (kotlin.math.sin(angle) * radius * fraction).toFloat())
                    }
                    fun polygon(values: List<Offset>) = Path().apply {
                        moveTo(values.first().x, values.first().y)
                        values.drop(1).forEach { lineTo(it.x, it.y) }; close()
                    }
                    for (ring in 1..4) drawPath(polygon(chart.points.indices.map { vertex(it, ring / 4.0) }), axis.copy(alpha = .25f), style = Stroke(1.dp.toPx()))
                    val shape = polygon(chart.points.indices.map { vertex(it, chart.points[it].second / max) })
                    drawPath(shape, colors[0].copy(alpha = .25f))
                    drawPath(shape, colors[0], style = Stroke(2.dp.toPx()))
                    chart.points.indices.forEach { drawLine(axis.copy(alpha = .3f), center, vertex(it, 1.0)); drawCircle(colors[0], 3.dp.toPx(), vertex(it, chart.points[it].second / max)) }
                } else {
                    val inset = 10.dp.toPx().coerceAtMost(size.width / 4)
                    val h = (size.height - inset * 2).coerceAtLeast(1f)
                    val w = (size.width - inset * 2).coerceAtLeast(1f)
                    val xs = if (chart.type in setOf("scatter", "xy-line")) chart.points.map { it.first.toDouble() } else chart.points.indices.map { it.toDouble() }
                    val xmin = xs.min()
                    val xrange = (xs.max() - xmin).takeIf { it > 0 } ?: 1.0
                    fun point(i: Int, value: Double = chart.points[i].second): Offset = Offset(inset + w * ((xs[i] - xmin) / xrange).toFloat(), inset + h * ((max - value) / range).toFloat())
                    val zero = inset + h * (max / range).toFloat()
                    for (tick in 0..4) {
                        val y = inset + h * tick / 4f
                        drawLine(axis.copy(alpha = .15f), Offset(inset, y), Offset(inset + w, y), strokeWidth = 1.dp.toPx())
                    }
                    if (chart.type in setOf("scatter", "xy-line") && xmin <= 0.0 && xs.max() >= 0.0) {
                        val xZero = inset + w * ((-xmin) / xrange).toFloat()
                        drawLine(axis, Offset(xZero, inset), Offset(xZero, inset + h), strokeWidth = 1.dp.toPx())
                    }
                    drawLine(axis, Offset(inset, zero), Offset(inset + w, zero), strokeWidth = 1.dp.toPx())
                    if (chart.type == "area") {
                        val area = Path().apply {
                            moveTo(point(0).x, zero)
                            chart.points.indices.forEach { lineTo(point(it).x, point(it).y) }
                            lineTo(point(chart.points.lastIndex).x, zero); close()
                        }
                        drawPath(area, colors[0].copy(alpha = .22f))
                    }
                    if (chart.type != "scatter") for (i in 1 until chart.points.size) drawLine(colors[0], point(i - 1), point(i), strokeWidth = 2.dp.toPx())
                    for (i in chart.points.indices) drawCircle(colors[0], radius = (if (selected == i) 7 else 4).dp.toPx(), center = point(i))
                    for (i in chart.secondary.indices) {
                        if (i > 0) drawLine(colors[1], point(i - 1, chart.secondary[i - 1]), point(i, chart.secondary[i]), strokeWidth = 2.dp.toPx())
                        drawCircle(colors[1], radius = (if (selected == i) 7 else 4).dp.toPx(), center = point(i, chart.secondary[i]))
                    }
                }
            }
        }
        if (chart.secondary.isNotEmpty()) {
            chart.seriesNames.forEachIndexed { i, name ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.padding(top = 4.dp).size(12.dp).background(colors[i], RoundedCornerShape(3.dp)))
                    Text(name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (chart.type in setOf("line", "area", "scatter", "radar", "multi-line", "xy-line")) {
            Text("Scale: ${format.format(min)} – ${format.format(max)}", style = MaterialTheme.typography.labelSmall)
        }
        if (chart.type in setOf("scatter", "xy-line")) {
            val xs = chart.points.map { it.first.toDouble() }
            Text("X: ${format.format(xs.min())} – ${format.format(xs.max())}", style = MaterialTheme.typography.labelSmall)
        }
        chart.points.forEachIndexed { index, (label, value) ->
            val color = colors[index % colors.size]
            Row(Modifier.fillMaxWidth().clickable { selected = if (selected == index) -1 else index }.background(if (selected == index) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chart.type == "timeline") Canvas(Modifier.width(20.dp).height(30.dp)) {
                    if (index > 0) drawLine(axis, Offset(center.x, 0f), center, 1.dp.toPx())
                    if (index < chart.points.lastIndex) drawLine(axis, center, Offset(center.x, size.height), 1.dp.toPx())
                    drawCircle(colors[0], 5.dp.toPx(), center)
                }
                if (chart.type in setOf("pie", "donut")) Box(Modifier.padding(top = 4.dp).size(12.dp).background(color, RoundedCornerShape(3.dp)))
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(if (chart.secondary.isNotEmpty()) "${chart.seriesNames[0]}: ${format.format(value)} / ${chart.seriesNames[1]}: ${format.format(chart.secondary[index])}" else format.format(value) + if (chart.type in setOf("pie", "donut")) " (${format.format(value / total * 100)}%)" else "", style = if (chart.type == "stats") MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
            }
            if (chart.type == "progress") Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                drawRect(axis.copy(alpha = .16f))
                drawRect(colors[0], size = androidx.compose.ui.geometry.Size((size.width * value / 100).toFloat(), size.height))
            }
            if (chart.type == "grouped-bar") Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                val zero = ((-min) / range * size.width).toFloat()
                val barHeight = size.height * .42f
                listOf(value, chart.secondary[index]).forEachIndexed { series, v ->
                    val end = ((v - min) / range * size.width).toFloat()
                    drawRect(colors[series], topLeft = Offset(minOf(zero, end), series * size.height * .58f), size = androidx.compose.ui.geometry.Size(kotlin.math.abs(end - zero), barHeight))
                }
                drawLine(axis, Offset(zero, 0f), Offset(zero, size.height), strokeWidth = 1.dp.toPx())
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
