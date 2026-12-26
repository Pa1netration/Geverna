package com.geverna.presentation.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun ChatDiagramView(diagram: ChatDiagram) {
    val scheme = MaterialTheme.colorScheme
    val nodeWidth = 132.dp
    val spacing = 16.dp
    val nodeHeight = 76.dp
    val rowHeight = 116.dp
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (diagram) {
            is ChatDiagram.Flow -> {
                Text("Flowchart", style = MaterialTheme.typography.titleMedium)
                val columns = diagram.layers.maxOf { it.size }
                val graphWidth = nodeWidth * columns + spacing * (columns - 1)
                val positions = diagram.layers.flatMapIndexed { row, layer ->
                    layer.mapIndexed { col, key ->
                        key to Pair((graphWidth - (nodeWidth * layer.size + spacing * (layer.size - 1))) / 2 + (nodeWidth + spacing) * col, rowHeight * row)
                    }
                }.toMap()
                Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    Box(Modifier.width(graphWidth).height(rowHeight * (diagram.layers.size - 1) + nodeHeight)) {
                        Canvas(Modifier.matchParentSize()) {
                            diagram.edges.forEach { (a, b) ->
                                val (ax, ay) = positions.getValue(a)
                                val (bx, by) = positions.getValue(b)
                                val start = Offset((ax + nodeWidth / 2).toPx(), (ay + nodeHeight).toPx())
                                val end = Offset((bx + nodeWidth / 2).toPx(), by.toPx())
                                val middle = (start.y + end.y) / 2
                                drawLine(scheme.onSurfaceVariant, start, Offset(start.x, middle), 1.5.dp.toPx())
                                drawLine(scheme.onSurfaceVariant, Offset(start.x, middle), Offset(end.x, middle), 1.5.dp.toPx())
                                drawLine(scheme.onSurfaceVariant, Offset(end.x, middle), end, 1.5.dp.toPx())
                                drawLine(scheme.onSurfaceVariant, end, end + Offset(-5.dp.toPx(), -7.dp.toPx()), 1.5.dp.toPx())
                                drawLine(scheme.onSurfaceVariant, end, end + Offset(5.dp.toPx(), -7.dp.toPx()), 1.5.dp.toPx())
                            }
                        }
                        positions.forEach { (id, pos) ->
                            Box(Modifier.offset(pos.first, pos.second).size(nodeWidth, nodeHeight)
                                .background(scheme.primaryContainer, RoundedCornerShape(12.dp))
                                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp)).padding(6.dp),
                                contentAlignment = Alignment.Center) {
                                Text(diagram.labels.getValue(id), style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onPrimaryContainer, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                // Exact textual edge list remains available even if labels wrap at large font scales.
                diagram.edges.forEach { (from, to) ->
                    Text("${diagram.labels.getValue(from)} → ${diagram.labels.getValue(to)}", style = MaterialTheme.typography.labelSmall)
                }
            }
            is ChatDiagram.Sequence -> {
                Text("Sequence diagram", style = MaterialTheme.typography.titleMedium)
                val people = diagram.participants.keys.toList()
                val colWidth = 112.dp
                val graphWidth = colWidth * people.size
                val header = 70.dp
                val step = 82.dp
                Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    Box(Modifier.width(graphWidth).height(header + step * diagram.messages.size)) {
                        Canvas(Modifier.matchParentSize()) {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                            fun x(id: String) = (colWidth * people.indexOf(id) + colWidth / 2).toPx()
                            people.forEach { id -> drawLine(scheme.outline, Offset(x(id), header.toPx()), Offset(x(id), size.height), 1.dp.toPx(), pathEffect = dash) }
                            diagram.messages.forEachIndexed { i, m ->
                                val y = (header + step * i + 62.dp).toPx()
                                val a = Offset(x(m.from), y); val b = Offset(x(m.to), y)
                                drawLine(scheme.primary, a, b, 2.dp.toPx(), pathEffect = if (m.dashed) dash else null)
                                val direction = if (b.x > a.x) -1 else 1
                                drawLine(scheme.primary, b, b + Offset(7.dp.toPx() * direction, -5.dp.toPx()), 2.dp.toPx())
                                drawLine(scheme.primary, b, b + Offset(7.dp.toPx() * direction, 5.dp.toPx()), 2.dp.toPx())
                            }
                        }
                        people.forEachIndexed { i, id ->
                            Box(Modifier.offset(x = colWidth * i + 4.dp).size(colWidth - 8.dp, header - 8.dp)
                                .background(scheme.primaryContainer, RoundedCornerShape(10.dp)).padding(4.dp), contentAlignment = Alignment.Center) {
                                Text(diagram.participants.getValue(id), style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer, textAlign = TextAlign.Center)
                            }
                        }
                        diagram.messages.forEachIndexed { i, m ->
                            val a = people.indexOf(m.from); val b = people.indexOf(m.to)
                            Box(Modifier.offset(x = colWidth * minOf(a,b) + colWidth / 2, y = header + step * i + 4.dp)
                                .size(colWidth * kotlin.math.abs(a-b), 54.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                                Text(m.text, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                diagram.messages.forEach { m -> Text("${diagram.participants.getValue(m.from)} → ${diagram.participants.getValue(m.to)}: ${m.text}", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}
