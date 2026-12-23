package com.geverna.data.localruntime

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LocalEngineHolder(
    private val delegate: LocalRuntime
) : LocalRuntime {
    private val mutex = Mutex()
    private val metrics = kotlinx.coroutines.flow.MutableStateFlow(LocalDiagnostics())
    override val diagnostics: kotlinx.coroutines.flow.StateFlow<LocalDiagnostics> = metrics
    private var contextChars = 0L
    private var contextTextOnly = true
    @Volatile private var cancelRequested = false

    private var loadedSpec: LocalEngineSpec? = null

    override fun isNpuAvailable(): Boolean = delegate.isNpuAvailable()

    override suspend fun loadEngine(spec: LocalEngineSpec) = withGenerationLock {
        if (loadedSpec == spec) return@withGenerationLock
        if (loadedSpec != null) {
            delegate.closeConversation()
            delegate.unloadEngine()
            loadedSpec = null
        }
        try {
            val start = System.nanoTime()
            delegate.loadEngine(spec)
            loadedSpec = spec
            metrics.value = LocalDiagnostics(modelFile = java.io.File(spec.modelPath).name, backend = spec.accelerator, contextLimit = spec.maxTokens, loadMs = elapsedMs(start))
        } catch (error: Throwable) {
            loadedSpec = null
            metrics.value = LocalDiagnostics()
            // A cancelled or failed load can publish the native engine before this method
            // records it. Release that engine even when the calling coroutine is cancelled.
            withContext(NonCancellable) {
                runCatching { delegate.closeConversation() }
                runCatching { delegate.unloadEngine() }
            }
            throw error
        }
    }

    override suspend fun createConversation(config: LocalConversationConfig) = withGenerationLock {
        delegate.createConversation(config)
        contextChars = (config.systemPrompt?.length ?: 0).toLong() + config.initialMessages.sumOf { it.text.length.toLong() }
        contextTextOnly = config.tools.isEmpty() && config.initialMessages.none { it.images.isNotEmpty() || it.imageIds.isNotEmpty() }
    }

    override fun sendMessage(text: String, images: List<ByteArray>): Flow<LocalRuntimeEvent> = channelFlow {
        withGenerationLock {
            val start = System.nanoTime()
            val sample = LocalTimingSample(start)
            cancelRequested = false
            contextChars += text.length
            contextTextOnly = contextTextOnly && images.isEmpty()
            var done = false
            var failed = false
            try {
                delegate.sendMessage(text, images).collect { event ->
                    when (event) {
                        is LocalRuntimeEvent.TextDelta -> sample.text(event.text.length, System.nanoTime())
                        is LocalRuntimeEvent.ThinkingDelta -> { contextTextOnly = false }
                        is LocalRuntimeEvent.Error -> failed = true
                        LocalRuntimeEvent.Done -> done = true
                    }
                    send(event)
                }
            } finally {
                contextChars += sample.characters
                val result = sample.finish(System.nanoTime())
                metrics.value = metrics.value.copy(
                    lastSample = result.copy(completed = done && !failed && !cancelRequested),
                    lastSampleModel = loadedSpec?.let { java.io.File(it.modelPath).name },
                    approximateContextTokens = if (contextTextOnly && done && !failed && !cancelRequested) estimateTextTokens(contextChars) else null
                )
            }
        }
    }

    override fun cancelActive() {
        cancelRequested = true
        delegate.cancelActive()
    }

    override suspend fun closeConversation() = withGenerationLock {
        delegate.closeConversation()
        contextChars = 0L
        metrics.value = metrics.value.copy(approximateContextTokens = null)
    }

    override suspend fun unloadEngine() {
        delegate.cancelActive()
        withGenerationLock {
            delegate.closeConversation()
            delegate.unloadEngine()
            loadedSpec = null
            metrics.value = metrics.value.copy(modelFile = null, backend = null, contextLimit = null, approximateContextTokens = null)
        }
    }

    override suspend fun trimIdleEngine() {
        if (coroutineContext[GenerationLock] != null) return
        if (!mutex.tryLock()) return
        try {
            withContext(GenerationLock()) {
                if (loadedSpec == null) return@withContext
                delegate.closeConversation()
                delegate.unloadEngine()
                loadedSpec = null
                metrics.value = metrics.value.copy(modelFile = null, backend = null, contextLimit = null, approximateContextTokens = null)
            }
        } finally {
            mutex.unlock()
        }
    }

    override fun isEngineLoaded(spec: LocalEngineSpec): Boolean = loadedSpec == spec

    override fun hasOpenConversation(): Boolean = delegate.hasOpenConversation()

    override suspend fun <T> runExclusive(block: suspend LocalRuntime.() -> T): T = withGenerationLock {
        block(this)
    }

    override fun <T> runExclusiveFlow(
        onContended: suspend () -> Unit,
        block: suspend LocalRuntime.() -> Flow<T>
    ): Flow<T> = channelFlow {
        if (coroutineContext[GenerationLock] != null) {
            block(this@LocalEngineHolder).collect { send(it) }
            return@channelFlow
        }
        var locked = mutex.tryLock()
        if (!locked) {
            onContended()
            mutex.lock()
            locked = true
        }
        try {
            withContext(GenerationLock()) {
                block(this@LocalEngineHolder).collect { send(it) }
            }
        } finally {
            if (locked) mutex.unlock()
        }
    }

    private suspend fun <T> withGenerationLock(block: suspend () -> T): T {
        if (coroutineContext[GenerationLock] != null) {
            return block()
        }
        return mutex.withLock {
            withContext(GenerationLock()) { block() }
        }
    }
}

private class GenerationLock : AbstractCoroutineContextElement(GenerationLock) {
    companion object Key : CoroutineContext.Key<GenerationLock>
}
