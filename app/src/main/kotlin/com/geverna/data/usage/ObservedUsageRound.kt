package com.geverna.data.usage

import android.content.Context
import com.geverna.data.agent.ProviderEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/** Observe each completed provider round once, including completed tool-call rounds. */
internal fun Flow<ProviderEvent>.observeUsageRound(
    context: Context,
    provider: String,
    model: String,
    contextLimit: Int? = null
): Flow<ProviderEvent> = flow {
    val tracker = UsageRoundTracker(System.nanoTime())
    collect { event ->
        when (event) {
            is ProviderEvent.TextDelta -> if (event.text.isNotEmpty()) tracker.output(System.nanoTime())
            is ProviderEvent.ThinkingDelta -> if (event.text.isNotEmpty()) tracker.output(System.nanoTime())
            is ProviderEvent.Usage -> tracker.usage(event.inputTokens, event.outputTokens, event.cachedTokens, event.cacheWriteTokens, event.reasoningTokens)
            is ProviderEvent.Failed -> tracker.fail()
            ProviderEvent.Completed -> tracker.complete()
            else -> Unit
        }
        emit(event)
    }
    tracker.finish(System.nanoTime(), System.currentTimeMillis(), provider, model, contextLimit)?.let { round ->
        try {
            withContext(Dispatchers.IO) { UsageRoundStore.append(context, round) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // A metrics-storage failure must never turn a valid reply into a chat error.
        }
    }
}
