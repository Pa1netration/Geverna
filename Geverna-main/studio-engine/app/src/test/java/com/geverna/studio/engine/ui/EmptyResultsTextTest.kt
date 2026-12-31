package com.geverna.studio.engine.ui

import androidx.test.core.app.ApplicationProvider
import com.geverna.studio.engine.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** ⭐ Audit A14-7: a filter that matches nothing said "Nothing starred yet". */
@RunWith(RobolectricTestRunner::class)
class EmptyResultsTextTest {
    @Test
    fun aFilterThatMatchesNothingDoesNotTalkAboutStars() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals(R.string.results_no_favourites, emptyResultsText(filtered = false))
        assertFalse("star" in ctx.getString(emptyResultsText(filtered = true)).lowercase())
    }
}
