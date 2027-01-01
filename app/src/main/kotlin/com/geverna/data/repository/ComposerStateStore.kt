package com.geverna.data.repository

import android.content.Context

/** Device-local text drafts and the per-conversation plugin choices; never a grant of tool access. */
internal class ComposerStateStore(context: Context) {
    private val prefs = runCatching { context.getSharedPreferences(FILE, Context.MODE_PRIVATE) }.getOrNull()

    fun draft(key: String): String = prefs?.getString(key, "").orEmpty()

    fun saveDraft(key: String, text: String) {
        val store = prefs ?: return
        if (draft(key) == text) return
        store.edit().apply { if (text.isEmpty()) remove(key) else putString(key, text) }.apply()
    }

    fun moveDraft(oldKey: String, newKey: String, text: String) {
        val store = prefs ?: return
        store.edit().apply {
            remove(oldKey)
            if (text.isEmpty()) remove(newKey) else putString(newKey, text)
        }.apply()
    }

    fun plugin(key: String): String? = prefs?.getString(pluginKey(key), null)

    fun savePlugin(key: String, uid: String?) {
        prefs?.edit()?.apply {
            remove(LEGACY_PLUGIN)
            if (uid == null) remove(pluginKey(key)) else putString(pluginKey(key), uid)
        }?.apply()
    }

    fun movePlugin(oldKey: String, newKey: String) {
        if (oldKey == newKey) return
        val uid = plugin(oldKey)
        prefs?.edit()?.apply {
            remove(pluginKey(oldKey))
            remove(LEGACY_PLUGIN)
            if (uid == null) remove(pluginKey(newKey)) else putString(pluginKey(newKey), uid)
        }?.apply()
    }

    fun clearConversation(key: String) {
        prefs?.edit()?.remove(key)?.remove(pluginKey(key))?.remove(LEGACY_PLUGIN)?.apply()
    }

    companion object {
        const val FILE = "chat_composer_state_v1"
        private const val LEGACY_PLUGIN = "last_plugin"
        private fun pluginKey(draftKey: String) = "plugin/$draftKey"
        fun draftKey(chatId: Int, profiles: List<String>): String =
            if (chatId > 0) "draft/chat/$chatId" else "draft/new/${profiles.distinct().sorted().joinToString(",")}"
    }
}
