package com.geverna.data.repository

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.geverna.data.model.CloudModelOption
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CloudModelStoreInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().context

    @Before
    @After
    fun clear() {
        context.getSharedPreferences(CloudModelStore.FILE, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun legacyMigrationAndOrderedLabelsAreIsolatedByProfile() {
        val store = CloudModelStore(context)
        val rows = listOf(CloudModelOption("model-b", "Pantas 🌱"), CloudModelOption("model-a", "Teliti"))
        assertEquals(listOf(CloudModelOption("model-a")), store.load("one", "model-a"))
        assertTrue(store.save("one", rows))
        assertEquals(rows, CloudModelStore(context).load("one", "model-b"))
        assertEquals(rows.reversed(), store.load("one", "model-a"))
        assertEquals(listOf(CloudModelOption("model-c")), store.load("two", "model-c"))
        assertFalse(store.save("one", listOf(CloudModelOption("a"), CloudModelOption("a"))))
        assertEquals(rows, store.load("one", "model-b"))
        store.remove("one")
        assertEquals(listOf(CloudModelOption("model-b")), store.load("one", "model-b"))
    }
}
