package com.geverna.presentation.ui.studio

/** Fixed diagnostic data only; never accepts prompts, model outputs or external images. */
internal object SyntheticImagePipeline {
    const val WIDTH = 64
    const val HEIGHT = 64
    const val MAX_PNG_BYTES = 128 * 1024
    data class Check(val name: String, val passed: Boolean)
    fun fixedTensor(): FloatArray = FloatArray(WIDTH * HEIGHT * 3) { i ->
        val x = (i / 3) % WIDTH
        val y = (i / 3) / WIDTH
        when (i % 3) { 0 -> x / 63f; 1 -> y / 63f; else -> if ((x / 8 + y / 8) % 2 == 0) 0.25f else 0.75f }
    }
    fun pixels(width: Int, height: Int, channels: Int, values: FloatArray): IntArray {
        require(width == WIDTH && height == HEIGHT && channels == 3)
        require(values.size == WIDTH * HEIGHT * 3)
        require(values.all { it.isFinite() && it in 0f..1f })
        fun quantize(v: Float) = kotlin.math.round(v * 255f).toInt()
        return IntArray(WIDTH * HEIGHT) { i ->
            val j = i * 3
            (255 shl 24) or (quantize(values[j]) shl 16) or (quantize(values[j+1]) shl 8) or quantize(values[j+2])
        }
    }
    fun pngHeaderValid(bytes: ByteArray): Boolean {
        if (bytes.size !in 33..MAX_PNG_BYTES) return false
        val signature = byteArrayOf(137.toByte(),80,78,71,13,10,26,10)
        if (!bytes.copyOfRange(0,8).contentEquals(signature)) return false
        fun intAt(i: Int): Int = (0..3).fold(0) { a,j -> (a shl 8) or (bytes[i+j].toInt() and 255) }
        return intAt(8) == 13 && bytes.copyOfRange(12,16).contentEquals(byteArrayOf(73,72,68,82)) && intAt(16) == WIDTH && intAt(20) == HEIGHT
    }
    fun selfTests(): List<Check> {
        val t = fixedTensor()
        fun rejects(w: Int = WIDTH, h: Int = HEIGHT, c: Int = 3, v: FloatArray = t) = runCatching { pixels(w,h,c,v) }.isFailure
        return listOf(
            Check("Fixed tensor length", t.size == 12288),
            Check("Fixed tensor deterministic", t.contentEquals(fixedTensor())),
            Check("Invalid width rejected", rejects(w = Int.MAX_VALUE)),
            Check("Invalid height rejected", rejects(h = 0)),
            Check("Invalid channels rejected", rejects(c = 4)),
            Check("Truncated tensor rejected", rejects(v = t.copyOf(t.size-1))),
            Check("NaN rejected", rejects(v = t.copyOf().apply { this[0] = Float.NaN })),
            Check("Infinity rejected", rejects(v = t.copyOf().apply { this[0] = Float.POSITIVE_INFINITY })),
            Check("Negative value rejected", rejects(v = t.copyOf().apply { this[0] = -0.1f })),
            Check("Out of range value rejected", rejects(v = t.copyOf().apply { this[0] = 1.1f })),
            Check("RGB origin correct", pixels(WIDTH,HEIGHT,3,t).first() == 0xff000040.toInt()),
            Check("RGB final pixel correct", pixels(WIDTH,HEIGHT,3,t).last() == 0xffffff40.toInt()),
            Check("Invalid PNG rejected", !pngHeaderValid(ByteArray(33))),
            Check("Oversized PNG rejected", !pngHeaderValid(ByteArray(MAX_PNG_BYTES+1))),
            Check("Production remains blocked", !ContentSafetyReadiness.generationEnabled && !ContentSafetyReadiness.productionAssessment().prerequisitesMet)
        )
    }
}
