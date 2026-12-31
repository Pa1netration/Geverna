package com.geverna.data.context

/** Selection is request-local; no transcript or checkpoint is rewritten. */
internal object RelevantTurnSelector {
    data class Candidate(val text: String, val tokens: Int)

    private val words = Regex("[\\p{L}\\p{N}]+")
    private val common = setOf(
        "what", "which", "about", "with", "from", "that", "this", "have", "does", "please",
        "would", "could", "should", "tell", "explain", "again", "your", "the", "and", "for",
        "apa", "yang", "dan", "saya", "anda", "untuk", "dengan", "dalam", "daripada",
        "boleh", "tolong", "terangkan", "tentang", "semula", "adakah", "bagaimana", "ini", "itu"
    )

    private fun terms(text: String): Set<String> = words.findAll(text.lowercase())
        .map { it.value }.filter { it.length >= 3 && it !in common }.toSet()

    /** Returns chronological indices, or null to keep the existing compaction path. */
    fun select(turns: List<Candidate>, query: String, budget: Int): List<Int>? {
        if (turns.size < 4 || budget <= 0 || turns.any { it.tokens <= 0 }) return null
        val queryTerms = terms(query)
        if (queryTerms.isEmpty()) return null
        // Current turn and two immediately preceding turns are indivisible and mandatory.
        val recentStart = turns.size - 3
        val selected = (recentStart until turns.size).toMutableSet()
        var remaining = budget.toLong() - selected.sumOf { turns[it].tokens.toLong() }
        if (remaining < 0) return null
        val ranked = (0 until recentStart).map { index ->
            index to terms(turns[index].text).count { it in queryTerms }
        }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenByDescending { it.first })
        // No reliable lexical match: let the existing summarizer handle the history.
        for ((index, _) in ranked) {
            val cost = turns[index].tokens.toLong()
            if (cost <= remaining) {
                selected.add(index)
                remaining -= cost
            }
        }
        if (selected.size == 3 || selected.size == turns.size) return null
        // Use spare capacity on recent older turns, not just lexical matches.
        for (index in recentStart - 1 downTo 0) {
            if (index in selected) continue
            val cost = turns[index].tokens.toLong()
            if (cost <= remaining) {
                selected.add(index)
                remaining -= cost
            }
        }
        return selected.sorted().takeIf { it.size < turns.size }
    }
}
