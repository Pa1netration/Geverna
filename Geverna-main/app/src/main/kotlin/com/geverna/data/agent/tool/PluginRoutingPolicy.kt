package com.geverna.data.agent.tool

/** Routing is evaluated before MCP discovery. Null selection is Auto, empty is Off. */
internal object PluginRoutingPolicy {
    private val greeting = Regex("^(?:hi|hello|hey|hai|helo|hye|salam|assalamualaikum|good morning|good afternoon|good evening|selamat pagi|selamat petang|selamat malam)[\\s.!?,😊👋]*$", RegexOption.IGNORE_CASE)
    private val timeRequest = Regex("\\b(?:today|tomorrow|yesterday|date|time|timezone|hari ini|esok|semalam|tarikh|waktu|pukul|masa sekarang)\\b", RegexOption.IGNORE_CASE)
    fun isGreeting(query: String) = greeting.matches(query.trim())
    fun dateRequested(query: String?) = query == null || timeRequest.containsMatchIn(query)
    fun urlRequested(query: String?) = query == null || Regex("https?://", RegexOption.IGNORE_CASE).containsMatchIn(query)
    fun webSearchRequested(query: String?) = query == null || Regex("\\b(?:search|look up|find online|browse|latest|cari|carikan|semak|terkini|berita)\\b", RegexOption.IGNORE_CASE).containsMatchIn(query)
    fun connectionRequested(query: String?, selection: String?, uid: String, name: String, alias: String): Boolean {
        if (selection != null) return selection.isNotEmpty() && selection == uid
        if (query == null) return true
        if (isGreeting(query)) return false
        if (Regex("^/plugin(?:\\s|$)", RegexOption.IGNORE_CASE).containsMatchIn(query.trimStart())) return true
        return listOf(name, alias).filter { it.isNotBlank() }.any {
            Regex("(?<![\\p{L}\\p{N}_])" + Regex.escape(it) + "(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE).containsMatchIn(query)
        }
    }
}
