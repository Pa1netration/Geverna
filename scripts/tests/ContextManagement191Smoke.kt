package com.geverna.data.context

fun main() {
    fun turn(text: String, tokens: Int = 20) = RelevantTurnSelector.Candidate(text, tokens)
    val turns = listOf(
        turn("Projek aurora menggunakan Kotlin"), turn("cuaca esok", 100),
        turn("topik astronomi", 100), turn("nota terkini 1"),
        turn("nota terkini 2"), turn("Apakah bahasa projek aurora?")
    )
    var passed = 0
    fun verify(name: String, condition: Boolean) {
        check(condition) { name }
        println("PASS: $name")
        passed++
    }
    val selected = RelevantTurnSelector.select(turns, turns.last().text, 80)
    verify("Malay relevant old turn", selected == listOf(0, 3, 4, 5))
    verify("mandatory recent turns", selected?.takeLast(3) == listOf(3, 4, 5))
    verify("fits budget", selected != null && selected.sumOf { turns[it].tokens } <= 80)
    verify("case insensitive", RelevantTurnSelector.select(turns, "AURORA", 80) == selected)
    verify("no lexical match delegates", RelevantTurnSelector.select(turns, "unmatched", 80) == null)
    verify("generic query delegates", RelevantTurnSelector.select(turns, "apa yang anda", 80) == null)
    verify("current and recent exceed budget", RelevantTurnSelector.select(turns, "aurora", 59) == null)
    verify("old relevant turn exceeds budget", RelevantTurnSelector.select(turns, "aurora", 79) == null)
    verify("full history fits delegates", RelevantTurnSelector.select(turns, "aurora", 300) == null)
    verify("short history delegates", RelevantTurnSelector.select(turns.takeLast(3), "aurora", 80) == null)
    val ranked = listOf(turn("apple banana"), turn("apple"), turn("recent one"), turn("recent two"), turn("apple banana"))
    verify("stronger overlap wins", RelevantTurnSelector.select(ranked, "apple banana", 80) == listOf(0, 2, 3, 4))
    val tied = ranked.toMutableList().also { it[1] = turn("apple banana") }
    verify("recency breaks ties", RelevantTurnSelector.select(tied, "apple banana", 80) == listOf(1, 2, 3, 4))
    verify("invalid budget rejected", RelevantTurnSelector.select(turns, "aurora", 0) == null)
    println("$passed checks passed")
}
