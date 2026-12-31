package com.geverna.data.memory

import com.geverna.data.security.SecretVault
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class SharedMemoryStore @Inject constructor(private val vault: SecretVault) {
    data class Snapshot(val notes: String = "", val scope: MemoryPolicy.Scope = MemoryPolicy.Scope.OFF)
    private val mutex = Mutex()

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
        true
    }

    suspend fun prompt(base: String?, onDevice: Boolean): String? {
        val snapshot = load()
        return MemoryPolicy.augment(base, snapshot.notes, snapshot.scope, onDevice)
    }
}
