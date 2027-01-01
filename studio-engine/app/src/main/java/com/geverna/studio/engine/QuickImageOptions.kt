package com.geverna.studio.engine

/** Empty fields retain model defaults. Presets never contain prompts or credentials. */
internal data class QuickImageOptions(
    val modelId: String = "",
    val size: String = "",
    val aspect: String = "",
    val steps: String = "",
    val cfg: String = "",
    val scheduler: String = "",
) {
    fun validNumbers(): Boolean =
        (steps.isEmpty() || steps.toIntOrNull()?.let { it in 1..60 } == true) &&
        (cfg.isEmpty() || cfg.toDoubleOrNull()?.let { it.isFinite() && it in 1.0..20.0 } == true)

    fun dimensions(): Pair<Int, Int>? {
        val parts = size.split('x')
        if (parts.size != 2) return null
        val w = parts[0].toIntOrNull() ?: return null
        val h = parts[1].toIntOrNull() ?: return null
        return if (w in 1..2048 && h in 1..2048) w to h else null
    }

    fun allowed(model: String, sizes: List<String>, aspects: List<String>, samplers: List<String>, tuning: Boolean): Boolean =
        (modelId.isEmpty() || modelId == model) && validNumbers() &&
        (size.isEmpty() || (dimensions() != null && size in sizes)) &&
        (aspect.isEmpty() || aspect in aspects) &&
        (if (tuning) scheduler.isEmpty() || scheduler in samplers else steps.isEmpty() && cfg.isEmpty() && scheduler.isEmpty())
}
