package com.geverna.studio.engine

fun main() {
    var count = 0
    fun checkCase(ok: Boolean) { check(ok) { "Check ${count + 1} failed" }; count++ }
    val valid = QuickImageOptions("model", "512x768", "4:3", "20", "7.5", "euler")
    fun allowed(p: QuickImageOptions, model: String = "model", tuning: Boolean = true) =
        p.allowed(model, listOf("512x768", "512x512"), listOf("4:3"), listOf("euler"), tuning)
    checkCase(allowed(valid))
    checkCase(allowed(QuickImageOptions()))
    checkCase(!allowed(valid, "other"))
    checkCase(!allowed(valid, tuning = false))
    checkCase(allowed(QuickImageOptions("model", "512x512"), tuning = false))
    for (value in listOf("", "1", "60", "25")) checkCase(allowed(valid.copy(steps = value)))
    for (value in listOf("0", "61", "-1", "1.5", "NaN", "999999999999999999999", " ")) checkCase(!allowed(valid.copy(steps = value)))
    for (value in listOf("", "1", "20", "7.5")) checkCase(allowed(valid.copy(cfg = value)))
    for (value in listOf("NaN", "Infinity", "-Infinity", "0", "20.01", "abc", "-1")) checkCase(!allowed(valid.copy(cfg = value)))
    for (value in listOf("0x0", "2049x512", "512x-1", "512x512x512", "512", "512X768", "1024x1024")) checkCase(!allowed(valid.copy(size = value)))
    checkCase(valid.dimensions() == (512 to 768))
    checkCase(!allowed(valid.copy(aspect = "16:9")))
    checkCase(!allowed(valid.copy(scheduler = "unknown")))
    checkCase(allowed(valid.copy(size = "", aspect = "", scheduler = "")))
    println("PASS: $count QuickImageOptions policy checks")
}
