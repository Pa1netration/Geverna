package com.geverna.studio.engine

fun main() {
    var checks = 0
    fun verify(value: Boolean) { check(value); checks++ }
    val supported = listOf("img2img", "inpaint", "flux_edit", "upscale", "remove_bg")
    val rejected = listOf("", "txt2img", "t2v", "t2v14", "i2v", "music", "motion", "h3_ref", "face_edit", "animate_portrait", "snapref", "swap_i2i", "swap_t2i", "custom", "INPAINT", "inpaint ", "../inpaint", "https://example.org", "core.output")
    supported.forEach { verify(LocalImageEditor.supports(it)) }
    rejected.forEach { verify(!LocalImageEditor.supports(it)) }
    verify(LocalImageEditor.SECTION == "image-editor")
    println("PASS: $checks local editor routing checks")
}
