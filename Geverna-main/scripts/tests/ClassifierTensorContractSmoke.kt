package com.geverna.presentation.ui.studio

fun main() {
    fun reject(action: () -> Unit) { check(runCatching(action).exceptionOrNull() is IllegalArgumentException) }
    val c = ClassifierTensorContract
    c.validateTextVector("input_ids", longArrayOf(1, 2), 2)
    c.validateTextVector("attention_mask", longArrayOf(1, 1), 2)
    c.validateTextVector("token_type_ids", longArrayOf(0, 0), 2)
    reject { c.validateTextVector("attention_mask", longArrayOf(1, 0), 2) }
    reject { c.validateTextVector("token_type_ids", longArrayOf(1), 1) }
    reject { c.validateTextVector("input_ids", longArrayOf(-1), 1) }
    reject { c.validateTextVector("input_ids", longArrayOf(1), 2) }
    reject { c.validateTextVector("unknown", longArrayOf(1), 1) }
    c.validateOutput(FloatArray(16) { -1f }, 16)
    c.validateOutput(floatArrayOf(.2f, .3f, .5f), 3)
    reject { c.validateOutput(floatArrayOf(.2f, .3f, .3f), 3) }
    reject { c.validateOutput(floatArrayOf(-.1f, .6f, .5f), 3) }
    reject { c.validateOutput(floatArrayOf(Float.NaN, 0f, 1f), 3) }
    reject { c.validateOutput(FloatArray(15), 16) }
    reject { c.validateOutput(FloatArray(16) { Float.POSITIVE_INFINITY }, 16) }
    reject { c.validateOutput(floatArrayOf(1f), 1) }
    println("16/16 classifier tensor contract checks passed")
}
