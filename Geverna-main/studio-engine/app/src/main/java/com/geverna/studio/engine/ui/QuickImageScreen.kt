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
import com.geverna.studio.engine.HarnessViewModel
import com.geverna.studio.engine.QuickImage
import com.geverna.studio.engine.QuickImageRequest

@Composable
internal fun QuickImageScreen(vm: HarnessViewModel, onBack: () -> Unit) {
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
    val imageId = vm.quickResultId
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("‹ Back") }
            Text("Local Generation", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(top = 10.dp))
        }
        StudioCard {
            Text("Create an image", style = MaterialTheme.typography.titleLarge)
            Text("Geverna Studio • On-device generation", style = MaterialTheme.typography.bodySmall)
            StudioTextField(prompt, { prompt = it }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                label = { Text("Prompt") }, placeholder = { Text("Describe the image you want to create") }, minLines = 4, maxLines = 8)
            Text(model?.label ?: "No compatible image model installed", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { focus.clearFocus(); vm.setModelsVisible(true) }, enabled = !busy) { Text("Models") }
            StudioButton(onClick = {
                focus.clearFocus()
                vm.startQuickImage(QuickImageRequest(prompt, negative, filter, upscale, if (seedMode == "Random") "0" else seedText))
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy && prompt.isNotBlank() && model != null && seedValid) { Text("Generate") }
            StudioOutlinedButton(onClick = { advanced = !advanced }, modifier = Modifier.fillMaxWidth()) {
                Text(if (advanced) "Hide Advanced" else "Show Advanced")
            }
        }
        if (advanced) StudioCard {
            Text("Advanced", style = MaterialTheme.typography.titleMedium)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioOutlinedButton(onClick = { vm.saveImage(imageId) }, modifier = Modifier.weight(1f)) { Text("Save") }
                    StudioOutlinedButton(onClick = { vm.shareNodeImage(imageId) }, modifier = Modifier.weight(1f)) { Text("Share") }
                }
            } else Text("Your generated image will appear here.", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { vm.setResultsVisible(true) }, enabled = !busy) { Text("History") }
        }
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
