package com.geverna.studio.engine

import com.geverna.studio.engine.canvas.Workflow
import com.geverna.studio.engine.canvas.defaultWorkflow

/** Fixed text-to-image recipe. No arbitrary graph or execution request comes from an intent. */
internal data class QuickImageRequest(
    val prompt: String,
    val negative: String,
    val photoFilter: String,
    val upscale: String,
    val seed: String = "0",
)

internal object QuickImage {
    const val PROMPT = "quick_prompt"
    const val SAMPLER = "quick_generate"
    const val OUTPUT = "quick_output"
    val filters = listOf("None", "Auto colour", "Warm", "Cool", "Vivid")
    val scales = listOf("Off", "2x", "3x", "4x")

    fun validSeed(seed: String): Boolean = seed.matches(Regex("[0-9]{1,10}")) && seed.toIntOrNull()?.let { it >= 0 } == true

    fun supports(spec: ModelSpec): Boolean = !spec.mature && !spec.matte && !spec.fill &&
        !spec.isInpaint && !spec.family.edit && spec.family != Family.WAN &&
        SdSampler.ALL.any { it.family == spec.family && !it.inpaint }

    fun matches(graph: Graph): Boolean = graph.nodes.size == 3 && graph.nodes.map { it.id }.toSet() == setOf(PROMPT, SAMPLER, OUTPUT) &&
        graph.byId[PROMPT]?.type == "core.prompt" && graph.byId[OUTPUT]?.type == MediaOutputNode.name &&
        graph.byId[SAMPLER]?.type in IMAGE_SAMPLER_TYPES &&
        graph.byId[SAMPLER]?.inputs == sources("prompt" to PROMPT) &&
        graph.byId[OUTPUT]?.inputs == sources("media" to SAMPLER)

    fun workflow(request: QuickImageRequest, spec: ModelSpec, res: Res): Workflow {
        require(request.prompt.isNotBlank() && supports(spec))
        require(request.photoFilter in filters && request.upscale in scales && validSeed(request.seed))
        val base = defaultWorkflow()
        val names = mapOf("prompt" to PROMPT, "generate" to SAMPLER, "output" to OUTPUT)
        val output = mutableMapOf(MediaOutputNode.AUTOSAVE to "true")
        when (request.photoFilter) {
            "Auto colour" -> output[MediaOutputNode.AUTO_COLOR] = "true"
            "Warm", "Cool", "Vivid" -> {
                output[MediaOutputNode.ADJUST] = "true"
                if (request.photoFilter == "Vivid") output[MediaOutputNode.SATURATION] = "0.25"
                else output[MediaOutputNode.WARMTH] = if (request.photoFilter == "Warm") "0.25" else "-0.25"
            }
        }
        if (request.upscale != "Off") {
            output[MediaOutputNode.UPSCALE] = "true"
            output[MediaOutputNode.SCALE] = request.upscale
        }
        // Existing sampler family, native model defaults and existing screened output node.
        return base.copy(graph = Graph(listOf(
            Node(PROMPT, "core.prompt", params = mapOf("prompt" to request.prompt.trim(), "negative" to request.negative.trim())),
            Node(SAMPLER, SdSampler.typeFor(spec.family, false), params = mapOf(
                "model" to spec.id, "width" to res.width.toString(), "height" to res.height.toString(), "seed" to request.seed.toInt().toString()),
                inputs = sources("prompt" to PROMPT)),
            Node(OUTPUT, MediaOutputNode.name, params = output, inputs = sources("media" to SAMPLER)),
        )), positions = base.positions.mapKeys { names.getValue(it.key) })
    }
}
