package com.geverna.data.memory

import com.geverna.data.security.SecretVault
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class SharedMemoryStore @Inject constructor(private val vault: SecretVault) {
    data class Snapshot(val notes: String = "", val scope: MemoryPolicy.Scope = MemoryPolicy.Scope.OFF)
    private val mutex = Mutex()
    data class RetrievalStats(val selected: Int, val total: Int, val estimatedTokens: Int, val budget: Int, val status: String)
    private val _retrievalStats = MutableStateFlow<RetrievalStats?>(null)
    val retrievalStats = _retrievalStats.asStateFlow()

    private suspend fun readText(ref: String): String? {
        val bytes = vault.read(ref) ?: return null
        return try { bytes.decodeToString(throwOnInvalidSequence = true) } finally { bytes.fill(0) }
    }

    private suspend fun writeText(ref: String, text: String) {
        val bytes = text.encodeToByteArray()
        try { vault.put(ref, bytes) } finally { bytes.fill(0) }
    }

    suspend fun load(): Snapshot = mutex.withLock {
        val notes = MemoryPolicy.normalize(readText(MemoryPolicy.NOTES_REF).orEmpty())
        val name = readScopeName()
        val scope = MemoryPolicy.Scope.entries.firstOrNull { it.name == name }
        Snapshot(notes, scope ?: MemoryPolicy.Scope.OFF)
    }

    private suspend fun readScopeName(): String? = readText(MemoryPolicy.CONSENT_REF)

    suspend fun save(notes: String, scope: MemoryPolicy.Scope) = mutex.withLock {
        val clean = MemoryPolicy.normalize(notes)
        _retrievalStats.value = null
        // Fail closed: revoke consent before replacing the record.
        vault.delete(MemoryPolicy.CONSENT_REF)
        if (clean.isEmpty()) vault.delete(MemoryPolicy.NOTES_REF)
        else writeText(MemoryPolicy.NOTES_REF, clean)
        if (clean.isNotEmpty() && scope != MemoryPolicy.Scope.OFF) writeText(MemoryPolicy.CONSENT_REF, scope.name)
    }

    /** Append atomically without changing the user's existing sharing consent. */
    suspend fun approve(text: String, category: MemorySuggestions.Category): Boolean = mutex.withLock {
        val notes = MemoryPolicy.normalize(readText(MemoryPolicy.NOTES_REF).orEmpty())
        val updated = MemorySuggestions.append(notes, text, category)
        if (updated == notes) return@withLock false
        writeText(MemoryPolicy.NOTES_REF, updated)
        _retrievalStats.value = null
        true
    }

    suspend fun prompt(base: String?, onDevice: Boolean, query: String, budget: Int, recordStats: Boolean = true): String? {
        val snapshot = load()
        val allowed = MemoryPolicy.allowed(snapshot.scope, onDevice)
        if (!allowed || budget <= 0) {
            if (recordStats) _retrievalStats.value = RetrievalStats(0, snapshot.notes.lineSequence().count { it.isNotBlank() }, 0, budget, if (!allowed) "Access disabled" else "No context budget")
            return base
        }
        val selection = MemoryRetrieval.select(snapshot.notes, query, budget)
        if (recordStats) _retrievalStats.value = RetrievalStats(selection.selected, selection.total, selection.estimatedTokens, selection.budget, if (selection.selected > 0) "Selected for context" else "No matching notes within budget")
        return MemoryPolicy.augment(base, selection.notes, snapshot.scope, onDevice)
    }
}
