package com.geverna.presentation.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos

@Composable
internal fun rememberPresentedStreamText(
    received: String,
    isTerminal: Boolean,
    contentIdentity: Any
): String {
    var visible by remember(contentIdentity) { mutableStateOf(received) }
    if (isTerminal) return received

    LaunchedEffect(contentIdentity, received) {
        var remainingMs = STREAM_PRESENTATION_CATCH_UP_MS
        if (visible != received) {
            visible = nextPresentedText(received, visible, 16L, remainingMs)
            remainingMs -= 16L
        }
        var lastFrame = 0L
        while (visible != received) {
            val frameTime = withFrameNanos { it }
            val deltaMs = if (lastFrame == 0L) {
                16L
            } else {
                ((frameTime - lastFrame) / 1_000_000L).coerceAtLeast(1L)
            }
            lastFrame = frameTime
            visible = nextPresentedText(received, visible, deltaMs, remainingMs)
            remainingMs = (remainingMs - deltaMs).coerceAtLeast(1L)
        }
    }
    return visible
}
