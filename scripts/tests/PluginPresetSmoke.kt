package com.geverna.presentation.ui.setting

fun main() {
    val entries = PluginPreset.catalog
    check(entries.size == 3)
    check(entries.map { it.id }.toSet().size == entries.size)
    check(entries.all { it.id.matches(Regex("[a-z][a-z0-9_]{0,31}")) })
    check(entries.all { java.net.URI(it.endpoint).let { uri -> uri.scheme == "https" && uri.host != null && uri.rawQuery == null && uri.userInfo == null } })
    check(entries.all { it.auth in setOf("NONE", "OAUTH") })
    check(entries.single { it.id == "microsoft_learn" }.matchesQuery("Microsoft code"))
    check(entries.single { it.id == "context7" }.matchesQuery("  oauth library  "))
    check(entries.all { it.matchesQuery(" ") })
    check(entries.none { it.matchesQuery("nonexistent") })
    check(entries.all { it.matches("other", it.endpoint + "/") })
    check(entries.none { it.matches("other", null) })
    println("11 preset checks passed")
}
