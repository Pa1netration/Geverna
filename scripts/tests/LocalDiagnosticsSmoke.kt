package com.geverna.data.localruntime

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private class Runtime : LocalRuntime {
    var loads = 0
    var unloads = 0
    var fail = false
    var think = false
    var wait = false
    var cancelled = false
    val entered = CompletableDeferred<Unit>()
    override suspend fun loadEngine(spec: LocalEngineSpec) { loads++ }
    override suspend fun createConversation(config: LocalConversationConfig) { }
    override fun sendMessage(text: String, images: List<ByteArray>): Flow<LocalRuntimeEvent> = flow {
        if (wait) { entered.complete(Unit); delay(1000) }
        if (think) emit(LocalRuntimeEvent.ThinkingDelta("hidden"))
        emit(LocalRuntimeEvent.TextDelta("abcd"))
        if (fail) emit(LocalRuntimeEvent.Error("failure")) else emit(LocalRuntimeEvent.Done)
    }
    override fun cancelActive() { cancelled = true }
    override suspend fun closeConversation() { }
    override suspend fun unloadEngine() { unloads++ }
}

fun main() = runBlocking {
    check(estimateTextTokens(0) == 0L && estimateTextTokens(5) == 2L)
    val sample = LocalTimingSample(0)
    sample.text(4, 1_000_000_000)
    sample.text(4, 2_000_000_000)
    check(sample.finish(2_000_000_000).let { it.firstTextMs == 1000L && it.durationMs == 2000L && it.charactersPerSecond == 4.0 })
    val fake = Runtime()
    val holder = LocalEngineHolder(fake)
    val spec = LocalEngineSpec("/private/model.litertlm", "cpu", 1024)
    val config = LocalConversationConfig(LocalSamplerConfig(20, .8f, .7f), null, emptyList())
    holder.loadEngine(spec)
    holder.loadEngine(spec)
    check(fake.loads == 1 && holder.diagnostics.value.modelFile == "model.litertlm")
    holder.createConversation(config)
    holder.sendMessage("abcd").collect { }
    check(holder.diagnostics.value.lastSample?.completed == true && holder.diagnostics.value.approximateContextTokens == 2L)
    fake.think = true
    holder.sendMessage("abcd").collect { }
    check(holder.diagnostics.value.approximateContextTokens == null)
    fake.fail = true
    holder.sendMessage("abcd").collect { }
    check(holder.diagnostics.value.lastSample?.completed == false)
    fake.fail = false; fake.think = false; fake.wait = true
    val job = launch { holder.sendMessage("test").collect { } }
    fake.entered.await()
    holder.trimIdleEngine()
    check(fake.unloads == 0)
    job.cancel(); job.join()
    check(holder.diagnostics.value.lastSample?.completed == false)
    holder.trimIdleEngine()
    check(fake.unloads == 1 && holder.diagnostics.value.modelFile == null)
    println("PASS: 9 diagnostics checks (timing, estimation, reuse, success, thinking, failure, active lock, cancellation, idle release)")
}
