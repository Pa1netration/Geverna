package com.geverna.studio.engine

import android.content.Context

/** One optional settings preset per model, private to this installation. */
internal object QuickImagePresets {
    private const val NAME = "geverna_studio_quick_image_presets_v1"
    private fun prefs(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    fun load(context: Context, id: String): QuickImageOptions? = runCatching {
        val p = prefs(context)
        if (!p.getBoolean("$id/saved", false)) return null
        fun get(key: String) = p.getString("$id/$key", "").orEmpty()
        QuickImageOptions(id, get("size"), get("aspect"), get("steps"), get("cfg"), get("scheduler"))
    }.getOrNull()

    fun save(context: Context, options: QuickImageOptions): Boolean = runCatching {
        val id = options.modelId
        require(id.isNotBlank() && options.validNumbers())
        prefs(context).edit().putString("$id/size", options.size).putString("$id/aspect", options.aspect)
            .putString("$id/steps", options.steps).putString("$id/cfg", options.cfg)
            .putString("$id/scheduler", options.scheduler).putBoolean("$id/saved", true).commit()
    }.getOrDefault(false)
}
