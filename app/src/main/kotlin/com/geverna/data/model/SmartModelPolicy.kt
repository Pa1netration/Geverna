package com.geverna.data.model

/** Advisory, on-device classification. Model-name hints are not capability guarantees. */
internal enum class ModelTask { UNSPECIFIED, CODING, MATHEMATICS, ANALYSIS, WRITING, GENERAL }

internal data class SmartModelCandidate(
    val id: String,
    val contextTokens: Int? = null,
    val thinkingHint: Boolean = false
)

internal object SmartModelPolicy {
    private val coding = Regex("\\b(code|coding|coder|programming|debug|debugging|kotlin|python|javascript|typescript|sql|gradle|github|termux|program|pengaturcaraan|kod|aturcara|kompilasi|compile|compiler)\\b", RegexOption.IGNORE_CASE)
    private val mathematics = Regex("\\b(math|mathematics|algebra|calculus|equation|integral|derivative|geometry|matematik|persamaan|kira|pengiraan|kalkulus|geometri|pecahan)\\b", RegexOption.IGNORE_CASE)
    private val analysis = Regex("\\b(analyse|analyze|analysis|reasoning|compare|evaluate|analisis|bandingkan|penaakulan|nilai|rumuskan)\\b", RegexOption.IGNORE_CASE)
    private val writing = Regex("\\b(write|rewrite|draft|essay|story|translate|writing|tulis|karangan|cerita|terjemah|terjemahkan|draf|surat)\\b", RegexOption.IGNORE_CASE)
    private val codeName = Regex("(?:^|[^a-z0-9])(?:coder|code|codestral|codellama|starcoder|starcoder2)(?:$|[^a-z0-9])", RegexOption.IGNORE_CASE)
    private val reasoningName = Regex("(?:^|[^a-z0-9])(?:reasoner|reasoning|thinking|deepseek-r1|o1|o3|o4)(?:$|[^a-z0-9])", RegexOption.IGNORE_CASE)
    private val noThinkingName = Regex("(?:^|[^a-z0-9])(?:nothink|no-think|non-thinking|non-reasoning)(?:$|[^a-z0-9])", RegexOption.IGNORE_CASE)

    fun classify(draft: String): ModelTask {
        val text = draft.take(4096)
        if (text.isBlank()) return ModelTask.UNSPECIFIED
        return when {
            coding.containsMatchIn(text) -> ModelTask.CODING
            mathematics.containsMatchIn(text) -> ModelTask.MATHEMATICS
            analysis.containsMatchIn(text) -> ModelTask.ANALYSIS
            writing.containsMatchIn(text) -> ModelTask.WRITING
            else -> ModelTask.GENERAL
        }
    }

    private fun score(task: ModelTask, candidate: SmartModelCandidate): Int {
        val code = codeName.containsMatchIn(candidate.id)
        val reasoning = !noThinkingName.containsMatchIn(candidate.id) &&
            (candidate.thinkingHint || reasoningName.containsMatchIn(candidate.id))
        return when (task) {
            ModelTask.CODING -> if (code) 2 else if (reasoning) 1 else 0
            ModelTask.MATHEMATICS, ModelTask.ANALYSIS -> if (reasoning) 2 else 0
            else -> 0
        }
    }

    /** Candidates must be supplied by one existing profile; never invent an ID or change profiles. */
    fun recommend(
        task: ModelTask,
        currentId: String,
        candidates: List<SmartModelCandidate>,
        local: Boolean,
        allowed: Boolean
    ): SmartModelCandidate? {
        if (!allowed || currentId.isBlank()) return null
        val current = candidates.firstOrNull { it.id == currentId } ?: return null
        val currentScore = score(task, current)
        return candidates.asSequence()
            .filter { it.id.isNotBlank() && it.id != currentId }
            .filter { candidate ->
                !local || (current.contextTokens != null && current.contextTokens > 0 &&
                    candidate.contextTokens != null && candidate.contextTokens >= current.contextTokens)
            }
            .filter { score(task, it) > currentScore }
            .sortedWith(compareByDescending<SmartModelCandidate> { score(task, it) }.thenBy { it.id })
            .firstOrNull()
    }
}
