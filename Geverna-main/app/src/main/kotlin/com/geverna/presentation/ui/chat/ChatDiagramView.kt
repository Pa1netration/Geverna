package com.geverna.presentation.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.GenericShape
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
                if (diagram.themedStyles) Text("Custom styling is displayed using the app theme.", style = MaterialTheme.typography.labelSmall)
                val horizontal = diagram.direction in setOf("LR", "RL")
                val reverse = diagram.direction in setOf("BT", "RL")
                val breadth = diagram.layers.maxOf { it.size }
                val depth = diagram.layers.size
                val level = diagram.layers.flatMapIndexed { i, layer -> layer.map { it to i } }.toMap()
                val crossEdges = diagram.edges.filter { (a,b) -> level.getValue(b) - level.getValue(a) > 1 }
                val gutter = if (crossEdges.isEmpty()) 0.dp else 16.dp + 8.dp * crossEdges.size
                val bodyWidth = if (horizontal) nodeWidth * depth + 64.dp * (depth - 1) else nodeWidth * breadth + spacing * (breadth - 1)
                val bodyHeight = if (horizontal) nodeHeight * breadth + spacing * (breadth - 1) else rowHeight * (depth - 1) + nodeHeight
                val graphWidth = bodyWidth + if (horizontal) 0.dp else gutter
                val graphHeight = bodyHeight + if (horizontal) gutter else 0.dp
                val positions = diagram.layers.flatMapIndexed { row, layer ->
                    val rank = if (reverse) depth - 1 - row else row
                    layer.mapIndexed { col, key ->
                        val x = if (horizontal) (nodeWidth + 64.dp) * rank else (bodyWidth - (nodeWidth * layer.size + spacing * (layer.size - 1))) / 2 + (nodeWidth + spacing) * col
                        val y = if (horizontal) (bodyHeight - (nodeHeight * layer.size + spacing * (layer.size - 1))) / 2 + (nodeHeight + spacing) * col else rowHeight * rank
                        key to Pair(x, y)
                    }
                }.toMap()
                Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    Box(Modifier.width(graphWidth).height(graphHeight)) {
                        Canvas(Modifier.matchParentSize()) {
                            val sign = if (reverse) -1 else 1
                            val lineWidth = 1.5.dp.toPx()
                            diagram.edges.forEach { edge ->
                                val (a,b) = edge
                                val (ax, ay) = positions.getValue(a)
                                val (bx, by) = positions.getValue(b)
                                val start = if (horizontal) Offset((ax + if (reverse) 0.dp else nodeWidth).toPx(), (ay + nodeHeight / 2).toPx()) else Offset((ax + nodeWidth / 2).toPx(), (ay + if (reverse) 0.dp else nodeHeight).toPx())
                                val end = if (horizontal) Offset((bx + if (reverse) nodeWidth else 0.dp).toPx(), (by + nodeHeight / 2).toPx()) else Offset((bx + nodeWidth / 2).toPx(), (by + if (reverse) nodeHeight else 0.dp).toPx())
                                val lane = crossEdges.indexOf(edge)
                                val points = if (horizontal) {
                                    val mid = (start.x + end.x) / 2
                                    if (lane < 0) listOf(start, Offset(mid,start.y), Offset(mid,end.y), end)
                                    else { val x1 = start.x + sign * 12.dp.toPx(); val x2 = end.x - sign * 12.dp.toPx(); val y = (bodyHeight + 8.dp + 8.dp * lane).toPx(); listOf(start,Offset(x1,start.y),Offset(x1,y),Offset(x2,y),Offset(x2,end.y),end) }
                                } else {
                                    val mid = (start.y + end.y) / 2
                                    if (lane < 0) listOf(start, Offset(start.x,mid), Offset(end.x,mid), end)
                                    else { val y1 = start.y + sign * 8.dp.toPx(); val y2 = end.y - sign * 8.dp.toPx(); val x = (bodyWidth + 8.dp + 8.dp * lane).toPx(); listOf(start,Offset(start.x,y1),Offset(x,y1),Offset(x,y2),Offset(end.x,y2),end) }
                                }
                                points.zipWithNext().forEach { (from,to) -> drawLine(scheme.onSurfaceVariant, from, to, lineWidth) }
                                val arrow1 = if (horizontal) Offset(-sign * 7.dp.toPx(), -5.dp.toPx()) else Offset(-5.dp.toPx(), -sign * 7.dp.toPx())
                                val arrow2 = if (horizontal) Offset(-sign * 7.dp.toPx(), 5.dp.toPx()) else Offset(5.dp.toPx(), -sign * 7.dp.toPx())
                                drawLine(scheme.onSurfaceVariant, end, end + arrow1, lineWidth)
                                drawLine(scheme.onSurfaceVariant, end, end + arrow2, lineWidth)
                            }
                        }
                        positions.forEach { (id, pos) ->
                            val shape = if (diagram.shapes[id] == "decision") GenericShape { size, _ ->
                                moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2); lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
                            } else RoundedCornerShape(if (diagram.shapes[id] in setOf("round", "circle")) 36.dp else 12.dp)
                            Box(Modifier.offset(pos.first, pos.second).size(nodeWidth, nodeHeight)
                                .background(scheme.primaryContainer, shape)
                                .border(1.dp, scheme.outlineVariant, shape).padding(6.dp), contentAlignment = Alignment.Center) {
                                Text(diagram.labels.getValue(id), style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onPrimaryContainer, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                diagram.edges.forEach { edge ->
                    val (from,to) = edge
                    val label = diagram.edgeLabels[edge]?.let { " ($it)" }.orEmpty()
                    Text("${diagram.labels.getValue(from)} → ${diagram.labels.getValue(to)}$label", style = MaterialTheme.typography.labelSmall)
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
