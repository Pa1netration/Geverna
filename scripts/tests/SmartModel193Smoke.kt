package com.geverna.data.model

fun main() {
    var passed = 0
    fun checkCase(name: String, condition: Boolean) {
        check(condition) { name }
        passed++
        println("PASS: $name")
    }
    val policy = SmartModelPolicy
    checkCase("blank draft", policy.classify(" ") == ModelTask.UNSPECIFIED)
    checkCase("Malay coding", policy.classify("Baiki kod aplikasi Kotlin") == ModelTask.CODING)
    checkCase("English coding", policy.classify("Debug this Python program") == ModelTask.CODING)
    checkCase("Malay mathematics", policy.classify("Selesaikan persamaan algebra") == ModelTask.MATHEMATICS)
    checkCase("English mathematics", policy.classify("Calculate this integral") == ModelTask.MATHEMATICS)
    checkCase("Malay analysis", policy.classify("Bandingkan kedua pilihan") == ModelTask.ANALYSIS)
    checkCase("Writing", policy.classify("Tulis surat rasmi") == ModelTask.WRITING)
    checkCase("General", policy.classify("Apa khabar?") == ModelTask.GENERAL)
    checkCase("Word boundaries", policy.classify("A decoding device") == ModelTask.GENERAL)
    val general = SmartModelCandidate("model-instruct", 4096)
    val coder = SmartModelCandidate("qwen-coder", 8192)
    val reason = SmartModelCandidate("deepseek-r1", 4096)
    val candidates = listOf(general, reason, coder)
    fun suggest(task: ModelTask, current: String = general.id, models: List<SmartModelCandidate> = candidates,
                local: Boolean = true, allowed: Boolean = true) = policy.recommend(task, current, models, local, allowed)?.id
    checkCase("prefer coding hint", suggest(ModelTask.CODING) == coder.id)
    checkCase("prefer reasoning hint", suggest(ModelTask.MATHEMATICS) == reason.id)
    checkCase("manual remains for general", suggest(ModelTask.GENERAL) == null)
    checkCase("manual remains for writing", suggest(ModelTask.WRITING) == null)
    checkCase("blocked when attachments or tools", suggest(ModelTask.CODING, allowed = false) == null)
    checkCase("no downgrade when already specialist", suggest(ModelTask.CODING, current = coder.id) == null)
    checkCase("no current model in eligible list", suggest(ModelTask.CODING, current = "missing") == null)
    checkCase("no invented candidate", suggest(ModelTask.CODING, models = listOf(general)) == null)
    checkCase("local smaller context excluded", suggest(ModelTask.CODING, models = listOf(general, coder.copy(contextTokens = 2048))) == null)
    checkCase("local unknown context excluded", suggest(ModelTask.CODING, models = listOf(general, coder.copy(contextTokens = null))) == null)
    checkCase("local current unknown context excluded", suggest(ModelTask.CODING, models = listOf(general.copy(contextTokens = null), coder)) == null)
    checkCase("cloud configured candidate with unknown capacity is advisory", suggest(ModelTask.CODING, models = listOf(general, coder.copy(contextTokens = null)), local = false) == coder.id)
    checkCase("no-think variant excluded for reasoning", suggest(ModelTask.MATHEMATICS, models = listOf(general, SmartModelCandidate("qwen-thinking-nothink", 4096, true))) == null)
    checkCase("catalog thinking hint", suggest(ModelTask.ANALYSIS, models = listOf(general, SmartModelCandidate("catalog-model", 4096, true))) == "catalog-model")
    checkCase("tie keeps current", suggest(ModelTask.CODING, current = coder.id, models = listOf(coder, SmartModelCandidate("other-coder", 8192))) == null)
    checkCase("deterministic tie", suggest(ModelTask.CODING, models = listOf(general, coder, SmartModelCandidate("a-coder", 8192))) == "a-coder")
    println("$passed Smart Model Selection checks passed.")
}
