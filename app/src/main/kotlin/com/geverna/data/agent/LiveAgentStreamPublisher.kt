package com.geverna.data.agent

import com.geverna.data.database.entity.AssistantTimelineItem
import com.geverna.data.database.entity.MessageV2
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val AGENT_STREAM_CHECKPOINT_INTERVAL_MILLIS = 250L

data class LiveAgentResponseSnapshot(
    val runId: String,
    val messageId: Int,
    val content: String,
    val thoughts: String,
    val timeline: List<AssistantTimelineItem>
)

internal class LiveAgentStreamPublisher(
    private val persistIntervalMillis: Long = AGENT_STREAM_CHECKPOINT_INTERVAL_MILLIS,
    private val persistScope: CoroutineScope,
    private val nanoTimeProvider: () -> Long = System::nanoTime,
    private val persist: suspend (MessageV2) -> Unit
) {
    private val _snapshots = MutableStateFlow<Map<String, LiveAgentResponseSnapshot>>(emptyMap())
    val snapshots = _snapshots.asStateFlow()

    private val latest = ConcurrentHashMap<String, MessageV2>()
    private val lastPersistNanos = ConcurrentHashMap<String, Long>()
    private val lastPersisted = ConcurrentHashMap<String, MessageV2>()
    private val lastPersistError = ConcurrentHashMap<String, Throwable>()
    private val delayedJobs = ConcurrentHashMap<String, Job>()
    private val persistJobs = ConcurrentHashMap<String, Job>()
    private val persistMutexes = ConcurrentHashMap<String, Mutex>()
    private val flushing = ConcurrentHashMap.newKeySet<String>()
    // Serialize job registration/removal, not database writes. Different runs can persist concurrently.
    private val scheduleLock = Any()

    fun publish(runId: String, message: MessageV2) {
        latest[runId] = message
        _snapshots.update { it + (runId to message.toLiveSnapshot(runId)) }
        if (runId !in flushing) {
            schedulePersist(runId)
        }
    }

    // The coordinator serializes publish/flush/clear for each run. Background checkpoint
    // jobs must be registered before starting, even on an immediate dispatcher.
    suspend fun flush(runId: String): Throwable? {
        val (delayed, pending) = synchronized(scheduleLock) {
            flushing += runId
            delayedJobs.remove(runId) to persistJobs[runId]
        }
        delayed?.cancelAndJoin()
        pending?.join()
        val message = latest[runId] ?: return lastPersistError[runId]
        return mutex(runId).withLock { persistSafely(runId, message) }
    }

    suspend fun clear(runId: String) {
        val (delayed, pending) = synchronized(scheduleLock) {
            flushing += runId
            delayedJobs.remove(runId) to persistJobs[runId]
        }
        delayed?.cancelAndJoin()
        pending?.cancelAndJoin()
        synchronized(scheduleLock) {
            persistJobs.remove(runId)
            latest.remove(runId)
            lastPersistNanos.remove(runId)
            lastPersisted.remove(runId)
            lastPersistError.remove(runId)
            persistMutexes.remove(runId)
            _snapshots.update { it - runId }
            flushing.remove(runId)
        }
    }

    private fun schedulePersist(runId: String) {
        val job = synchronized(scheduleLock) {
            if (runId in flushing) return
            if (persistJobs.containsKey(runId) || delayedJobs.containsKey(runId)) return

            val message = latest[runId] ?: return
            if (lastPersisted[runId] == message) return

            val now = nanoTimeProvider()
            val last = lastPersistNanos[runId]
            val waitMillis = if (last == null) {
                0L
            } else {
                persistIntervalMillis - (now - last) / 1_000_000L
            }

            if (waitMillis > 0L) {
                persistScope.launch(start = CoroutineStart.LAZY) {
                    delay(waitMillis)
                    synchronized(scheduleLock) { delayedJobs.remove(runId) }
                    schedulePersist(runId)
                }.also { delayedJobs[runId] = it }
            } else {
                persistScope.launch(start = CoroutineStart.LAZY) {
                    try {
                        mutex(runId).withLock {
                            val toPersist = latest[runId] ?: return@withLock
                            persistSafely(runId, toPersist)
                        }
                    } finally {
                        synchronized(scheduleLock) { persistJobs.remove(runId) }
                    }
                    schedulePersist(runId)
                }.also { persistJobs[runId] = it }
            }
        }
        job.start()
    }

    private suspend fun persistSafely(runId: String, message: MessageV2): Throwable? {
        if (lastPersisted[runId] == message) return null
        return try {
            persist(message)
            lastPersistNanos[runId] = nanoTimeProvider()
            // Room writes the complete entity, including terminal metadata.
            lastPersisted[runId] = message
            lastPersistError.remove(runId)
            null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            lastPersistNanos[runId] = nanoTimeProvider()
            lastPersistError[runId] = error
            error
        }
    }

    private fun mutex(runId: String): Mutex = persistMutexes.getOrPut(runId) { Mutex() }
}

internal fun MessageV2.toLiveSnapshot(runId: String) = LiveAgentResponseSnapshot(
    runId = runId,
    messageId = id,
    content = content,
    thoughts = thoughts,
    timeline = timeline
)
