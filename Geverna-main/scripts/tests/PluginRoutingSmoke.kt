package com.geverna.data.agent.tool
fun main() {
    val p = PluginRoutingPolicy
    val tests = listOf(
        "hello" to p.isGreeting("Hello."),
        "Malay greeting" to p.isGreeting("Hai!"),
        "not greeting" to !p.isGreeting("hello, explain Python"),
        "greeting no date" to !p.dateRequested("hello"),
        "date" to p.dateRequested("What is the current date?"),
        "Malay date" to p.dateRequested("Apakah tarikh hari ini?"),
        "auto general" to !p.connectionRequested("What is Python?", null, "d", "Daash", "daash"),
        "auto mention" to p.connectionRequested("@daash buat analisis", null, "d", "Daash", "daash"),
        "off explicit" to !p.connectionRequested("@daash", "", "d", "Daash", "daash"),
        "off slash" to !p.connectionRequested("/plugin daash", "", "d", "Daash", "daash"),
        "manual target" to p.connectionRequested("Analyse", "d", "d", "Daash", "daash"),
        "manual non-target" to !p.connectionRequested("Daash", "other", "d", "Daash", "daash"),
        "slash" to p.connectionRequested("/plugin get summary", null, "d", "Daash", "daash"),
        "alias boundary" to !p.connectionRequested("daashmore", null, "d", "Daash", "daash"),
        "search" to p.webSearchRequested("Cari maklumat terkini"),
        "not search" to !p.webSearchRequested("Write Python"),
        "url" to p.urlRequested("Read https://example.com"),
        "not url" to !p.urlRequested("Hello")
    )
    tests.forEach { (name, result) -> check(result) { name }; println("PASS: $name") }
    println("${tests.size}/${tests.size} passed")
}
