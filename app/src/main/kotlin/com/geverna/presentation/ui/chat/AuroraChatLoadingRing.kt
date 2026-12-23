package com.geverna.presentation.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A full circular track with a rotating highlight, independent of the avatar bitmap. */
@Composable
internal fun AuroraChatLoadingRing(
    modifier: Modifier = Modifier,
    diameter: Dp = 18.dp,
    strokeWidth: Dp = 2.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val rotation by rememberInfiniteTransition(label = "chat loading ring").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "chat loading rotation"
    )
    Canvas(
        modifier = modifier.size(diameter).semantics {
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }
    ) {
        val stroke = strokeWidth.toPx()
        // Inset the centerline by half the stroke plus an antialiasing margin.
        val radius = (size.minDimension / 2f - stroke / 2f - 1.dp.toPx())
            .coerceAtLeast(0f)
        if (radius > 0f) {
            val track = primary.copy(alpha = 0.5f)
            rotate(rotation, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(track, primary, tertiary, track),
                        center = center
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke)
                )
            }
        }
    }
}
