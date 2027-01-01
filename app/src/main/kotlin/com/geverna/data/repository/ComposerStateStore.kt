package com.geverna.data.repository

import android.content.Context

/** Device-local text drafts and the last explicit plugin choice; never a grant of tool access. */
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

    fun plugin(): String? = prefs?.getString(PLUGIN, null)

    fun savePlugin(uid: String?) {
        prefs?.edit()?.apply { if (uid == null) remove(PLUGIN) else putString(PLUGIN, uid) }?.apply()
    }

    companion object {
        const val FILE = "chat_composer_state_v1"
        private const val PLUGIN = "last_plugin"
        fun draftKey(chatId: Int, profiles: List<String>): String =
            if (chatId > 0) "draft/chat/$chatId" else "draft/new/${profiles.distinct().sorted().joinToString(",")}"
    }
}
