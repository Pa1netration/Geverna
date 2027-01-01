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
        store.savePlugin("example-plugin")
        val reopened = ComposerStateStore(context)
        assertEquals(text, reopened.draft(one))
        assertEquals("", reopened.draft(two))
        assertEquals("example-plugin", reopened.plugin())
        reopened.saveDraft(new, "new")
        reopened.moveDraft(new, two, "next unsent text")
        assertEquals("", store.draft(new))
        assertEquals("next unsent text", store.draft(two))
        assertEquals(text, store.draft(one))
        reopened.saveDraft(one, "")
        assertEquals("", store.draft(one))
        reopened.savePlugin("")
        assertEquals("", store.plugin())
        reopened.savePlugin(null)
        assertNull(store.plugin())
    }
}
