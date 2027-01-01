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
    val options: QuickImageOptions = QuickImageOptions(),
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

    // Only these families expose the full SD tuning controls here. Other families
    // retain native defaults; their existing Advanced workflow controls are unchanged.
    fun tuning(spec: ModelSpec): Boolean = spec.family == Family.SD15 || spec.family == Family.SDXL
    fun aspects(spec: ModelSpec): List<String> = if (spec.fixedCanvas) ModelCatalog.ASPECTS else emptyList()
    fun samplers(spec: ModelSpec): List<String> = if (tuning(spec)) ModelCatalog.schedulersFor(spec.family) else emptyList()
    fun sizeLabel(res: Res): String = "${res.width}x${res.height}"
    fun sizes(context: android.content.Context, spec: ModelSpec): List<Res> {
        if (spec.fixedCanvas) return emptyList()
        val candidates = spec.availableResolutions(context) + spec.bornAt +
            if (spec.isDit && !spec.fixedSizes) listOf(Res(512, 512), Res(768, 768), Res(1024, 1024),
                Res(768, 512), Res(512, 768), Res(1024, 576), Res(576, 1024)) else emptyList()
        return candidates.distinct().filter { spec.serves(context, it) && it.width in 1..2048 && it.height in 1..2048 }
            .sortedWith(compareBy({ it.area }, { it.width }))
    }

    fun matches(graph: Graph): Boolean = graph.nodes.size == 3 && graph.nodes.map { it.id }.toSet() == setOf(PROMPT, SAMPLER, OUTPUT) &&
        graph.byId[PROMPT]?.type == "core.prompt" && graph.byId[OUTPUT]?.type == MediaOutputNode.name &&
        graph.byId[SAMPLER]?.type in IMAGE_SAMPLER_TYPES &&
        graph.byId[SAMPLER]?.inputs == sources("prompt" to PROMPT) &&
        graph.byId[OUTPUT]?.inputs == sources("media" to SAMPLER)

    fun workflow(request: QuickImageRequest, spec: ModelSpec, res: Res): Workflow {
        require(request.prompt.isNotBlank() && supports(spec))
        require(request.photoFilter in filters && request.upscale in scales && validSeed(request.seed))
        val options = request.options
        require(options.allowed(spec.id, if (spec.fixedCanvas) emptyList() else listOf(sizeLabel(res)), aspects(spec), samplers(spec), tuning(spec)))
        val sampler = mutableMapOf(
            "model" to spec.id, "width" to res.width.toString(), "height" to res.height.toString(), "seed" to request.seed.toInt().toString())
        if (tuning(spec)) {
            sampler["steps"] = options.steps.ifEmpty { spec.steps.toString() }
            sampler["cfg"] = options.cfg.ifEmpty { spec.cfg.toString() }
            sampler["scheduler"] = options.scheduler.ifEmpty { spec.scheduler }
        }
        if (options.aspect.isNotEmpty()) sampler["aspect"] = options.aspect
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
            Node(SAMPLER, SdSampler.typeFor(spec.family, false), params = sampler,
                inputs = sources("prompt" to PROMPT)),
            Node(OUTPUT, MediaOutputNode.name, params = output, inputs = sources("media" to SAMPLER)),
        )), positions = base.positions.mapKeys { names.getValue(it.key) })
    }
}
