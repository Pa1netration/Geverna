package com.geverna.data.repository

import android.content.Context
import com.geverna.data.model.CloudModelOption
import com.geverna.data.model.CloudModelPolicy
import org.json.JSONArray
import org.json.JSONObject

/** Local UI metadata only; the first model ID is persisted in PlatformV2.model. */
internal class CloudModelStore(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(uid: String, defaultId: String): List<CloudModelOption> {
        val saved = runCatching {
            val array = JSONArray(prefs.getString(uid, "[]") ?: "[]")
            require(array.length() <= CloudModelPolicy.MAX_MODELS)
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                CloudModelOption(item.getString("id"), item.optString("label"))
            }
        }.getOrDefault(emptyList())
        return CloudModelPolicy.withDefault(defaultId, saved)
    }

    fun save(uid: String, options: List<CloudModelOption>): Boolean {
        val valid = CloudModelPolicy.validate(options) ?: return false
        val array = JSONArray()
        valid.forEach { array.put(JSONObject().put("id", it.id).put("label", it.label)) }
        return prefs.edit().putString(uid, array.toString()).commit()
    }

    fun remove(uid: String) { prefs.edit().remove(uid).apply() }

    companion object { const val FILE = "cloud_model_options_v1" }
}
