package com.geverna.data.image

import android.graphics.Bitmap
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudioEngineInstrumentedTest {
    @Test fun cloudflareRequestUsesFixedHostAndDimensions() {
        val request = StudioEngine.request(StudioModel.PHOENIX, "a".repeat(32), "A mountain", "16:9")
        assertTrue(request.url.startsWith("https://api.cloudflare.com/client/v4/accounts/"))
        assertEquals(1024, request.json.getInt("width"))
        assertEquals(576, request.json.getInt("height"))
    }

    @Test fun rejectsInvalidAccountAndUnsupportedRatio() {
        assertThrows(IllegalArgumentException::class.java) { StudioEngine.request(StudioModel.PHOENIX, "../../other", "A mountain", "1:1") }
        assertThrows(IllegalArgumentException::class.java) { StudioEngine.request(StudioModel.OPENAI, "", "A mountain", "16:9") }
    }

    @Test fun googleAndOpenAiRequestSchemas() {
        val google = StudioEngine.request(StudioModel.GOOGLE, "", "A tree", "4:3")
        assertEquals("4:3", google.json.getJSONObject("generationConfig").getJSONObject("imageConfig").getString("aspectRatio"))
        val openai = StudioEngine.request(StudioModel.OPENAI, "", "A tree", "2:3")
        assertEquals("1024x1536", openai.json.getString("size"))
        assertEquals(1, openai.json.getInt("n"))
    }

    @Test fun decodesBinaryAndBase64Image() {
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val raw = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        bitmap.recycle()
        val encoded = Base64.encodeToString(raw, Base64.NO_WRAP)
        val payload = JSONObject().put("data", org.json.JSONArray().put(JSONObject().put("b64_json", encoded))).toString().encodeToByteArray()
        assertEquals("png", StudioEngine.decode(StudioModel.PHOENIX, raw, "image/png").extension)
        assertArrayEquals(raw, StudioEngine.decode(StudioModel.OPENAI, payload, "application/json").bytes)
        assertThrows(StudioFailure::class.java) { StudioEngine.decode(StudioModel.OPENAI, "{}".encodeToByteArray(), "application/json") }
    }
}
