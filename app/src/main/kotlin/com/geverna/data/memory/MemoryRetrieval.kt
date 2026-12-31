package com.geverna.data.memory

import java.util.Locale

/** Local lexical ranking. No network, embeddings, or persistence of request diagnostics. */
object MemoryRetrieval {
    data class Selection(val notes: String, val selected: Int, val total: Int, val estimatedTokens: Int, val budget: Int)
    private val words = Regex("[\\p{L}\\p{N}]+")
    private val stop = setOf("saya", "anda", "awak", "yang", "dan", "the", "and", "what", "about", "my", "you", "for", "apa", "apakah", "ialah", "dalam", "untuk", "dari", "tentang", "adalah", "memori", "memory", "ingat", "remember", "preference", "project", "learning", "other")
    private fun terms(text: String) = words.findAll(text.lowercase(Locale.ROOT)).map { it.value }.filter { it.length > 1 && it !in stop }.toSet()
    // Conservative UTF-8 estimate; not an actual provider tokenizer.
    fun estimate(text: String): Int = (text.encodeToByteArray().size + 2) / 3
    fun budget(window: Int?, baseTokens: Int, queryTokens: Int, outputReserve: Int, toolTokens: Int, onDevice: Boolean): Int {
        if (window == null || window <= 0) return 0
        val remaining = window.toLong() - baseTokens - queryTokens - outputReserve - toolTokens - 128
        return minOf(window / 4L, remaining / 2, if (onDevice) 1024L else 4096L).coerceAtLeast(0).toInt()
    }
    fun select(notes: String, query: String, budget: Int): Selection {
        val lines = MemoryPolicy.normalize(notes).lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val queryTerms = terms(query)
        val broad = Regex("(?i)\\b(background|latar belakang|tentang saya|about me|who am i|siapa saya|kenali saya|my profile|profil saya|what do you know|apa yang anda tahu)\\b").containsMatchIn(query)
        val ranked = lines.mapIndexed { index, line ->
            val matches = terms(line).intersect(queryTerms).size
            val preference = line.startsWith("[Preference]", true) || line.startsWith("Saya lebih suka", true) || line.startsWith("I prefer", true)
            Triple(index, line, matches * 10 + if (preference) 2 else 0)
        }.filter { broad || it.third > 0 }.sortedWith(compareByDescending<Triple<Int,String,Int>> { it.third }.thenBy { it.first })
        val chosen = mutableListOf<String>()
        // Compute the fixed envelope once and add each quoted line's UTF-8 cost.
        val wrapperBytes = MemoryPolicy.augment(null, "x", MemoryPolicy.Scope.ALL, true)!!.encodeToByteArray().size - 1
        var bytes = wrapperBytes
        for ((_, line, _) in ranked) {
            val extra = line.encodeToByteArray().size + if (chosen.isEmpty()) 0 else 3
            if ((bytes + extra + 2) / 3 <= budget) { chosen.add(line); bytes += extra }
        }
        return Selection(chosen.joinToString("\n"), chosen.size, lines.size, if (chosen.isEmpty()) 0 else (bytes + 2) / 3, budget)
    }
}
