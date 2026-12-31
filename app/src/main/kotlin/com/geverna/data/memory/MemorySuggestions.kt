package com.geverna.data.memory

/** Conservative, on-device suggestions from user-authored text. Never saves automatically. */
object MemorySuggestions {
    const val MAX_NOTE = 500
    enum class Category(val label: String) { PREFERENCE("Preference"), PROJECT("Project"), LEARNING("Learning"), OTHER("Other") }
    data class Candidate(val text: String, val category: Category)
    private val explicit = Regex("^(?:please remember|remember that|remember:|ingat bahawa|ingatkan bahawa|ingat:|sila ingat)\\s+", RegexOption.IGNORE_CASE)
    private val preference = Regex("^(?:i prefer|i like|my preferred|saya lebih suka|saya suka|pilihan saya)\\b", RegexOption.IGNORE_CASE)
    private val project = Regex("^(?:my project is|i am working on|projek saya ialah|saya sedang membangunkan)\\b", RegexOption.IGNORE_CASE)
    private val learning = Regex("^(?:i am learning|i study|saya sedang belajar|saya sedang mempelajari)\\b", RegexOption.IGNORE_CASE)
    private val sensitive = Regex("(?:api[ _-]?key|password|kata laluan|bearer|access[ _-]?token|secret|private[ _-]?key|\\bsk-[a-z0-9]|\\b(?:\\d[ -]?){12,}\\b|[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}|alamat rumah|home address|passport|pasport)", RegexOption.IGNORE_CASE)
    fun suggest(message: String): Candidate? {
        if (message.length > MAX_NOTE || message.contains('\n') || message.contains('\r')) return null
        val clean = runCatching { MemoryPolicy.normalize(message) }.getOrNull() ?: return null
        if (clean.contains('?') || clean.contains('`') || clean.contains('<') || sensitive.containsMatchIn(clean)) return null
        val requested = explicit.containsMatchIn(clean)
        val text = clean.replaceFirst(explicit, "").trim()
        val category = when {
            preference.containsMatchIn(text) -> Category.PREFERENCE
            project.containsMatchIn(text) -> Category.PROJECT
            learning.containsMatchIn(text) -> Category.LEARNING
            requested -> Category.OTHER
            else -> return null
        }
        if (text.length !in 3..MAX_NOTE) return null
        return Candidate(text, category)
    }
    private fun key(text: String) = text.trim().replace(Regex("\\s+"), " ").trimEnd('.', '!', ' ').lowercase(java.util.Locale.ROOT)
    fun append(notes: String, text: String, category: Category): String {
        val clean = MemoryPolicy.normalize(text)
        require(clean.length in 3..MAX_NOTE && !clean.contains('\n') && !sensitive.containsMatchIn(clean))
        val existing = MemoryPolicy.normalize(notes)
        val duplicate = existing.lineSequence().any { line ->
            val plain = line.trim().removePrefix("- ").replaceFirst(Regex("^\\[(Preference|Project|Learning|Other)]\\s*"), "")
            key(plain) == key(clean)
        }
        if (duplicate) return existing
        return MemoryPolicy.normalize(listOf(existing, "[${category.label}] $clean").filter { it.isNotBlank() }.joinToString("\n"))
    }
    fun search(notes: String, query: String): List<String> = notes.lineSequence().filter { it.isNotBlank() && it.contains(query.trim(), ignoreCase = true) }.toList()
}
