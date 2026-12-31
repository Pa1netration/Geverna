package com.geverna.presentation.ui.studio

/** Validation of model I/O, not an authorization or safety verdict. */
internal object ClassifierTensorContract {
    fun validateTextVector(name: String, values: LongArray, length: Int) {
        require(length in 1..128 && values.size == length) { "Invalid text tensor length" }
        require(when (name) {
            "input_ids" -> values.all { it in 0L..1_000_000L }
            "attention_mask" -> values.all { it == 1L } // unpadded, complete fixture only
            "token_type_ids" -> values.all { it == 0L } // single sequence only
            else -> false
        }) { "Invalid text tensor contract" }
    }

    fun validateOutput(values: FloatArray, expected: Int) {
        require(expected == 16 || expected == 3) { "Unknown output contract" }
        require(values.size == expected && values.all { it.isFinite() }) { "Invalid classifier output" }
        if (expected == 3) {
            require(values.all { it in 0f..1f }) { "Image probabilities outside range" }
            require(kotlin.math.abs(values.sumOf { it.toDouble() } - 1.0) <= 0.001) {
                "Image probabilities not normalized"
            }
        }
    }
}
