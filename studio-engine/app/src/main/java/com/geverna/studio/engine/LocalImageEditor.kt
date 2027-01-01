package com.geverna.studio.engine

/** Only built-in still-image workflows, never arbitrary or externally supplied graphs. */
internal object LocalImageEditor {
    const val SECTION = "image-editor"
    private val recipeIds = setOf("img2img", "inpaint", "flux_edit", "upscale", "remove_bg")
    fun supports(id: String): Boolean = id in recipeIds
}
