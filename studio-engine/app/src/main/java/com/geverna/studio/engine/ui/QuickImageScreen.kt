package com.geverna.studio.engine.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import com.geverna.studio.engine.HarnessViewModel
import com.geverna.studio.engine.QuickImage
import com.geverna.studio.engine.QuickImageRequest
import com.geverna.studio.engine.QuickImageOptions
import com.geverna.studio.engine.QuickImagePresets

@Composable
internal fun QuickImageScreen(vm: HarnessViewModel, onBack: () -> Unit,
    footer: (@Composable () -> Unit)? = null, onWorkflow: (() -> Unit)? = null) {
    val graph = vm.canvas.workflow.graph
    var prompt by rememberSaveable { mutableStateOf(vm.lastQuickRequest?.prompt ?: "") }
    var negative by rememberSaveable { mutableStateOf(vm.lastQuickRequest?.negative ?: "") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(vm.lastQuickRequest?.photoFilter ?: "None") }
    var upscale by rememberSaveable { mutableStateOf(vm.lastQuickRequest?.upscale ?: "Off") }
    var seedText by rememberSaveable { mutableStateOf(vm.lastQuickRequest?.seed?.takeUnless { it == "0" } ?: "") }
    var seedMode by rememberSaveable { mutableStateOf(if (seedText.isBlank()) "Random" else "Fixed") }
    val seedValid = seedMode == "Random" || (QuickImage.validSeed(seedText) && seedText.toIntOrNull() != 0)
    val focus = LocalFocusManager.current
    val busy = vm.working || vm.quickPreparing
    val model = vm.quickModel
    val context = LocalContext.current
    val id = model?.id.orEmpty()
    val initial = vm.lastQuickRequest?.options?.takeIf { it.modelId == id }
    var size by key(id) { rememberSaveable(id) { mutableStateOf(initial?.size.orEmpty()) } }
    var aspect by key(id) { rememberSaveable(id) { mutableStateOf(initial?.aspect.orEmpty()) } }
    var steps by key(id) { rememberSaveable(id) { mutableStateOf(initial?.steps.orEmpty()) } }
    var cfg by key(id) { rememberSaveable(id) { mutableStateOf(initial?.cfg.orEmpty()) } }
    var scheduler by key(id) { rememberSaveable(id) { mutableStateOf(initial?.scheduler.orEmpty()) } }
    var presetNotice by key(id) { rememberSaveable(id) { mutableStateOf("") } }
    val sizes = model?.let { QuickImage.sizes(context, it).map(QuickImage::sizeLabel) }.orEmpty()
    val aspects = model?.let(QuickImage::aspects).orEmpty()
    val samplers = model?.let(QuickImage::samplers).orEmpty()
    val tuning = model?.let(QuickImage::tuning) == true
    val options = QuickImageOptions(id, size, aspect, steps, cfg, scheduler)
    val validOptions = options.allowed(id, sizes, aspects, samplers, tuning)
    val imageId = vm.quickResultId
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("‹ Back") }
            Text(if (footer == null) "Local Generation" else "Create", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(top = 10.dp))
        }
        StudioCard {
            Text("Create an image", style = MaterialTheme.typography.titleLarge)
            Text("Geverna Studio • On-device generation", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioFilterChip(selected = !advanced, onClick = { advanced = false }, label = { Text("Simple") })
                StudioFilterChip(selected = advanced, onClick = { advanced = true }, label = { Text("Advanced") })
            }
            StudioTextField(prompt, { prompt = it }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                label = { Text("Prompt") }, placeholder = { Text("Describe the image you want to create") }, minLines = 4, maxLines = 8)
            Text("Local image model", style = MaterialTheme.typography.labelLarge)
            var chooseModel by remember { mutableStateOf(false) }
            StudioOutlinedButton(onClick = { chooseModel = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy && vm.quickModels.isNotEmpty()) {
                Text((model?.label ?: "Choose a compatible installed model") + " ▾")
            }
            DropdownMenu(expanded = chooseModel, onDismissRequest = { chooseModel = false }) {
                vm.quickModels.forEach { spec ->
                    DropdownMenuItem(text = { Text(spec.label) }, onClick = { vm.chooseQuickModel(spec.id); chooseModel = false })
                }
            }
            if (model == null) Text("Select or download a compatible local image model before generating.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { focus.clearFocus(); vm.setModelsVisible(true) }, enabled = !busy) { Text("Manage local models") }
            if (sizes.isNotEmpty()) QuickChoice("Render resolution", listOf("Model default") + sizes,
                size.ifEmpty { "Model default" }, !busy) { size = if (it == "Model default") "" else it }
            if (aspects.isNotEmpty()) {
                QuickChoice("Output aspect ratio", listOf("Model default") + aspects,
                    aspect.ifEmpty { "Model default" }, !busy) { aspect = if (it == "Model default") "" else it }
                Text("Uses the existing fixed-canvas crop, not a larger render.", style = MaterialTheme.typography.bodySmall)
            }
            StudioButton(onClick = {
                focus.clearFocus()
                vm.startQuickImage(QuickImageRequest(prompt, negative, filter, upscale, if (seedMode == "Random") "0" else seedText, options))
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy && prompt.isNotBlank() && model != null && seedValid && validOptions) { Text("Generate") }
            StudioOutlinedButton(onClick = { advanced = !advanced }, modifier = Modifier.fillMaxWidth()) {
                Text(if (advanced) "Hide advanced settings" else "Advanced settings")
            }
        }
        if (advanced) StudioCard {
            Text("Advanced", style = MaterialTheme.typography.titleMedium)
            if (onWorkflow != null) {
                StudioOutlinedButton(onClick = onWorkflow, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Open Workflow Builder") }
                Text("Opens the existing workflow. Your Create draft stays here until you return.", style = MaterialTheme.typography.bodySmall)
            }
            StudioTextField(negative, { negative = it }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                label = { Text("Negative prompt") }, minLines = 2, maxLines = 5)
            Text("Effect depends on the selected model.", style = MaterialTheme.typography.bodySmall)
            QuickChoice("Seed", listOf("Random", "Fixed"), seedMode, !busy) { seedMode = it }
            if (seedMode == "Fixed") {
                StudioTextField(seedText, { seedText = it.take(10) }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                    label = { Text("Fixed seed") }, singleLine = true, isError = !seedValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = { Text("Enter 1–2147483647") })
                TextButton(onClick = { seedText = kotlin.random.Random.nextInt(1, Int.MAX_VALUE).toString() }, enabled = !busy) { Text("Pick random seed") }
            }
            if (model != null) {
                if (tuning) {
                    StudioTextField(steps, { steps = it.take(2) }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                        label = { Text("Steps (default ${model.steps})") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    StudioTextField(cfg, { cfg = it.take(8) }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                        label = { Text("Guidance / CFG (default ${model.cfg})") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    QuickChoice("Sampler", listOf("Model default") + samplers, scheduler.ifEmpty { "Model default" }, !busy) {
                        scheduler = if (it == "Model default") "" else it
                    }
                    Text("Leave blank for model defaults. Steps 1–60, CFG 1–20. Custom settings may change quality and render time.", style = MaterialTheme.typography.bodySmall)
                }
                if (!validOptions) Text("Unsupported settings. Reset or select valid values.", color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOutlinedButton(onClick = {
                        presetNotice = if (QuickImagePresets.save(context, options)) "Settings saved on device." else "Could not save settings."
                    }, enabled = !busy && validOptions, modifier = Modifier.weight(1f)) { Text("Save preset") }
                    StudioOutlinedButton(onClick = {
                        val saved = QuickImagePresets.load(context, id)
                        if (saved != null && saved.allowed(id, sizes, aspects, samplers, tuning)) {
                            size = saved.size; aspect = saved.aspect; steps = saved.steps; cfg = saved.cfg; scheduler = saved.scheduler
                            presetNotice = "Preset loaded."
                        } else presetNotice = "No compatible preset saved for this model."
                    }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Load preset") }
                }
                TextButton(onClick = { size = ""; aspect = ""; steps = ""; cfg = ""; scheduler = ""; presetNotice = "Model defaults restored." }, enabled = !busy) { Text("Reset settings") }
                if (presetNotice.isNotEmpty()) Text(presetNotice, style = MaterialTheme.typography.bodySmall)
                Text("Preset saves render settings only, not prompt, seed, filter or upscaler.", style = MaterialTheme.typography.bodySmall)
            }
            QuickChoice("Photo filter", QuickImage.filters, filter, !busy) { filter = it }
            QuickChoice("Resolution upscaler", QuickImage.scales, upscale, !busy) { upscale = it }
            Text("Uses the Studio post-processing engine. Extra model downloads may be required.", style = MaterialTheme.typography.bodySmall)
        }
        if (busy) StudioCard {
            Text(if (vm.quickPreparing) "Preparing model…" else "Studio is working…")
            val step = vm.runLog.step
            if (step != null && step.second > 0) LinearProgressIndicator(progress = { (step.first.toFloat() / step.second).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (vm.busy && !vm.quickPreparing) StudioOutlinedButton(onClick = vm::requestCancelRun) { Text("Cancel") }
        }
        vm.quickNotice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        vm.runError?.takeIf { QuickImage.matches(graph) && !busy }?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        StudioCard {
            Text("Result", style = MaterialTheme.typography.titleMedium)
            // A completed, screened Output only. No raw inference previews.
            val bitmap = imageId?.let(vm::imageFor)
            if (bitmap != null && imageId != null) {
                Image(bitmap, contentDescription = "Generated image", modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp), contentScale = ContentScale.Fit)
                vm.runLog.totalMs?.let { Text("Generated in %.1f s".format(it / 1000.0), style = MaterialTheme.typography.bodySmall) }
                vm.quickResultSeed?.let { actual ->
                    Text("Seed: $actual", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { seedText = actual; seedMode = "Fixed"; advanced = true }, enabled = QuickImage.validSeed(actual) && actual.toIntOrNull() != 0) { Text("Reuse seed") }
                }
                StudioOutlinedButton(onClick = { vm.offerLocalEditImage(imageId) }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("Edit image") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOutlinedButton(onClick = { vm.saveImage(imageId) }, modifier = Modifier.weight(1f)) { Text("Save") }
                    StudioOutlinedButton(onClick = { vm.shareNodeImage(imageId) }, modifier = Modifier.weight(1f)) { Text("Share") }
                }
            } else Text("Your generated image will appear here.", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { vm.setResultsVisible(true) }, enabled = !busy) { Text("History") }
        }
      }
      footer?.invoke()
    }
}

@Composable
private fun QuickChoice(title: String, choices: List<String>, value: String, enabled: Boolean, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Text(title, style = MaterialTheme.typography.labelLarge)
    Box {
        StudioOutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = enabled) { Text(value + " ▾") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}
