package com.geverna.presentation.ui.chat

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.geverna.presentation.theme.GevernaTheme
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Runs the actual Android SAX implementation and the production, script-free WebView. */
class ChatArtifactPreviewInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun asset(name: String): ByteArray = InstrumentationRegistry.getInstrumentation()
        .context.assets.open("artifacts/$name").use { it.readBytes() }

    @Test fun exactBulbFixturePassesAndroidValidatorAndWebViewFinishes() {
        val source = asset("bulb.svg").toString(Charsets.UTF_8)
        val result = validateArtifact(ChatArtifact("svg", source))
        assertNotNull(result.reason, result.html)
        assertTrue(result.html!!.contains("Gambarajah Komponen Mentol"))
        val ready = AtomicBoolean(false)
        lateinit var host: View
        composeRule.setContent {
            host = LocalView.current
            GevernaTheme {
                StaticArtifactWebView(result.html, Modifier.fillMaxSize()) { height -> ready.set(height > 0) }
            }
        }
        composeRule.waitUntil(timeoutMillis = 20_000) { ready.get() }
        composeRule.runOnIdle {
            val web = checkNotNull(host.findWebView())
            assertTrue(web.contentHeight > 0)
            assertTrue(!web.settings.javaScriptEnabled)
            assertTrue(!web.settings.allowFileAccess)
            assertTrue(!web.settings.allowContentAccess)
            assertTrue(web.settings.blockNetworkLoads)
        }
    }

    @Test fun embeddedRasterAndMissingImagePassAndroidValidator() {
        for ((filename, mime) in listOf("sample.png" to "png", "sample.jpg" to "jpeg")) {
            val payload = Base64.getEncoder().encodeToString(asset(filename))
            val result = validateArtifact(ChatArtifact("html", "<img src='data:image/$mime;base64,$payload' alt='Sample'>"))
            assertNotNull(result.reason, result.html)
            assertTrue(result.warnings.isEmpty())
        }
        val missing = validateArtifact(ChatArtifact("html", "<img src='gambar.jpg' alt='Gambar JPEG'>"))
        assertNotNull(missing.reason, missing.html)
        assertTrue(missing.warnings.isNotEmpty())
        assertTrue(!missing.html!!.contains("src=\"gambar.jpg\""))
    }

    private fun View.findWebView(): WebView? {
        if (this is WebView) return this
        if (this is ViewGroup) for (i in 0 until childCount) getChildAt(i).findWebView()?.let { return it }
        return null
    }
}
