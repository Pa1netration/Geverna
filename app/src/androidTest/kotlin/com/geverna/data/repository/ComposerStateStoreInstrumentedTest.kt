package com.geverna.data.repository

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ComposerStateStoreInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().context

    @Before
    @After
    fun clearTestPreferences() {
        context.getSharedPreferences(ComposerStateStore.FILE, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun draftAndPluginChoiceSurviveStoreRecreationAndRemainIsolated() {
        val store = ComposerStateStore(context)
        val one = ComposerStateStore.draftKey(101, listOf("a"))
        val two = ComposerStateStore.draftKey(102, listOf("a"))
        val new = ComposerStateStore.draftKey(0, listOf("a"))
        val text = "Draf belum dihantar 🌱\n".repeat(500)
        store.saveDraft(one, text)
        store.savePlugin(one, "example-plugin")
        store.savePlugin(two, "")
        val reopened = ComposerStateStore(context)
        assertEquals(text, reopened.draft(one))
        assertEquals("", reopened.draft(two))
        assertEquals("example-plugin", reopened.plugin(one))
        reopened.saveDraft(new, "new")
        reopened.moveDraft(new, two, "next unsent text")
        assertEquals("", store.draft(new))
        assertEquals("next unsent text", store.draft(two))
        assertEquals(text, store.draft(one))
        reopened.saveDraft(one, "")
        assertEquals("", store.draft(one))
        assertEquals("", store.plugin(two))
        assertNull(store.plugin(new))
        reopened.savePlugin(new, "other-plugin")
        reopened.movePlugin(new, two)
        assertNull(store.plugin(new))
        assertEquals("other-plugin", store.plugin(two))
        assertEquals("example-plugin", store.plugin(one))
        reopened.savePlugin(one, null)
        assertNull(store.plugin(one))
        reopened.clearConversation(two)
        assertNull(store.plugin(two))
        assertEquals("", store.draft(two))
    }
}
