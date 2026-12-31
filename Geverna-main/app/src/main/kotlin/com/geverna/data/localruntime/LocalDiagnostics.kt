package com.geverna.data.localruntime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class LocalDiagnostics(
    val modelFile: String? = null,
    val backend: String? = null,
    val contextLimit: Int? = null,
    val loadMs: Long? = null,
    val lastSample: LocalSample? = null,
    val lastSampleModel: String? = null,
    val approximateContextTokens: Long? = null
)

data class LocalSample(
    val firstTextMs: Long?,
    val durationMs: Long,
    val characters: Long,
    val charactersPerSecond: Double?,
    val completed: Boolean = false
)

internal val EmptyLocalDiagnostics: StateFlow<LocalDiagnostics> = MutableStateFlow(LocalDiagnostics())
internal fun elapsedMs(start: Long): Long = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(0L)
internal fun estimateTextTokens(characters: Long): Long = characters.coerceAtLeast(0L) / 4 + if (characters > 0 && characters % 4 != 0L) 1 else 0

/** Monotonic timings; visible UTF-16 code units are not tokenizer output. */
internal class LocalTimingSample(private val start: Long) {
    private var first: Long? = null
    var characters = 0L
        private set
    fun text(count: Int, now: Long) {
        if (count <= 0) return
        if (first == null) first = now
        characters += count
    }
    fun finish(now: Long): LocalSample {
        val duration = (now - start).coerceAtLeast(0L)
        val firstMs = first?.let { ((it - start).coerceAtLeast(0L)) / 1_000_000L }
        return LocalSample(firstMs, duration / 1_000_000L, characters,
            if (duration > 0 && characters > 0) characters * 1_000_000_000.0 / duration else null)
    }
}
