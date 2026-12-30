package com.geverna.presentation.ui.studio

import com.geverna.presentation.common.AuroraScaffold as Scaffold
import android.content.Intent
import com.geverna.BuildConfig
import android.content.ClipData
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geverna.data.image.StudioModel
import com.geverna.presentation.common.AuroraButton
import com.geverna.presentation.common.AuroraPanel
import com.geverna.presentation.ui.chat.MediaImageViewer
import com.geverna.presentation.ui.chat.MediaThumbnail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImageStudioScreen(onBack: () -> Unit, viewModel: StudioViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var studioTab by rememberSaveable { mutableStateOf("cloud") }
    var localNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val openLocal = {
        localNotice = null
        if (BuildConfig.BUILT_IN_STUDIO) {
            try {
                context.startActivity(Intent().setClassName(context.packageName, "com.abrah.nightmare.MainActivity")
                    .putExtra("com.geverna.studio.SECTION", "quick-image"))
            } catch (_: android.content.ActivityNotFoundException) { localNotice = "Built-in Studio is not available." }
            catch (_: SecurityException) { localNotice = "Android blocked Studio navigation." }
        } else localNotice = "Install the built-in Studio build to use local image generation."
    }
    var modelName by rememberSaveable { mutableStateOf(StudioModel.PHOENIX.name) }
    val model = StudioModel.valueOf(modelName)
    var ratio by rememberSaveable { mutableStateOf("1:1") }
    var account by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    // Never place API keys into saved instance state.
    var key by remember(model) { mutableStateOf("") }
    var rememberKey by remember(model) { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.checkKey(model) }
    LaunchedEffect(model, state.credentialsLoading, state.savedAccount) {
        if (!state.credentialsLoading && model.provider == "Cloudflare" && state.savedAccount.isNotEmpty()) account = state.savedAccount
    }
    val back = { if (state.busy) leaving = true else onBack() }
    BackHandler(state.busy) { leaving = true }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Image Studio") }, navigationIcon = {
            IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        })
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = studioTab == "cloud", onClick = { studioTab = "cloud" }, label = { Text("Cloud") }, enabled = !state.busy) }
                item { FilterChip(selected = studioTab == "preview", onClick = { studioTab = "preview"; openLocal() }, label = { Text("Local preview") }, enabled = !state.busy) }
                item { FilterChip(selected = studioTab == "geverna", onClick = { studioTab = "geverna" }, label = { Text("Geverna Studio") }, enabled = !state.busy) }
            }
            when (studioTab) {
                "preview" -> {
                    AuroraPanel {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Local preview", style = MaterialTheme.typography.headlineMedium)
                            Text("Generate an image from text using the built-in Geverna Studio engine. Models and results are shared with Studio.")
                            AuroraButton(onClick = openLocal, modifier = Modifier.fillMaxWidth(), enabled = BuildConfig.BUILT_IN_STUDIO) { Text("Open local image generator") }
                            localNotice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (!BuildConfig.BUILT_IN_STUDIO) Text("Local generation requires the built-in Studio build.")
                        }
                    }
                    return@Column
                }
                "geverna" -> { GevernaStudioPanel(); return@Column }
            }
            AuroraPanel {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("GEVERNA AURORA", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    Text("Imagine. Create.", style = MaterialTheme.typography.headlineMedium)
                    Text("Turn your ideas into images with a cloud provider.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AuroraPanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Image model", style = MaterialTheme.typography.titleMedium)
                    StudioModel.entries.forEach { choice ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = model == choice, enabled = !state.busy && !state.credentialsLoading, onClick = { if (model != choice) { viewModel.checkKey(choice); modelName = choice.name; ratio = "1:1"; account = "" } })
                            Column(Modifier.weight(1f)) { Text(choice.title); Text(choice.provider, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                    if (model.provider == "Cloudflare") OutlinedTextField(account, { account = it.take(32) }, Modifier.fillMaxWidth(),
                        label = { Text("Cloudflare account ID") }, singleLine = true, enabled = !state.busy && !state.credentialsLoading)
                    OutlinedTextField(key, { key = it.take(4096) }, Modifier.fillMaxWidth(),
                        label = { Text(if (state.savedKey) "API key (saved key available)" else "API key") },
                        visualTransformation = PasswordVisualTransformation(), singleLine = true, enabled = !state.busy && !state.credentialsLoading)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = rememberKey, onCheckedChange = { rememberKey = it }, enabled = !state.busy && !state.credentialsLoading)
                        Text(if (model.provider == "Cloudflare") "Remember account ID and key securely" else "Save key securely for Studio")
                    }
                    if (state.savedKey || state.savedAccount.isNotEmpty()) TextButton(onClick = { viewModel.forgetKey(model); account = ""; key = ""; rememberKey = false }, enabled = !state.busy && !state.credentialsLoading) { Text("Clear saved configuration") }
                    Text("Studio credentials are separate from chat. The selected provider receives your prompt; API usage may incur charges.", style = MaterialTheme.typography.bodySmall)
                }
            }
            AuroraPanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(prompt, { prompt = it.take(4000) }, Modifier.fillMaxWidth(), label = { Text("Describe your image") }, minLines = 4, enabled = !state.busy)
                    if (model == StudioModel.FLUX) Text("FLUX uses provider default dimensions; prompt limit 2048 characters.", style = MaterialTheme.typography.bodySmall) else {
                        Text("Aspect ratio", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(model.ratios) { value -> FilterChip(selected = ratio == value, onClick = { ratio = value }, label = { Text(value) }, enabled = !state.busy) }
                        }
                    }
                    AuroraButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth(), enabled = !state.busy && !state.credentialsLoading && prompt.isNotBlank() && (model != StudioModel.FLUX || prompt.length <= 2048) && (key.isNotBlank() || state.savedKey) && (model.provider != "Cloudflare" || account.matches(Regex("[a-fA-F0-9]{32}")))) { Text(if (state.selected == null) "Generate image" else "Generate / regenerate") }
                    if (state.busy) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Working…")
                        TextButton(onClick = viewModel::cancel) { Text("Cancel") }
                    }
                    state.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
            AuroraPanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Generated image", style = MaterialTheme.typography.titleMedium)
                    val selected = state.selected
                    if (selected == null) Text("Your generated images will appear here.") else {
                        MediaThumbnail(selected.absolutePath, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp)).clickable { viewer = true }, maxDimension = 1024, scale = ContentScale.Fit)
                        state.metadata[selected.name]?.let { details ->
                            val previous = StudioModel.entries.firstOrNull { it.name == details.model }
                            Text(details.prompt, style = MaterialTheme.typography.bodyMedium)
                            Text("${previous?.title ?: details.model} · ${details.width} × ${details.height} · ${details.ratio}", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { prompt = details.prompt; previous?.let { if (model != it) { viewModel.checkKey(it); modelName = it.name; account = "" }; ratio = details.ratio.takeIf { r -> r in it.ratios } ?: it.ratios.first() } }, enabled = !state.busy && !state.credentialsLoading) { Text("Reuse prompt") }
                        } ?: Text("Original prompt not available for this image.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = viewModel::saveToGallery, enabled = !state.busy) { Text("Save") }
                            TextButton(onClick = {
                                try {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", selected)
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = when (selected.extension) { "jpg" -> "image/jpeg"; "webp" -> "image/webp"; else -> "image/png" }
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        clipData = ClipData.newRawUri("Geverna image", uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share image"))
                                } catch (_: Exception) { Toast.makeText(context, "Unable to share image", Toast.LENGTH_SHORT).show() }
                            }, enabled = !state.busy) { Text("Share") }
                            TextButton(onClick = { delete = true }, enabled = !state.busy) { Text("Delete") }
                        }
                    }
                    Text("History · ${state.images.size}/50", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.images, key = { it.name }) { file ->
                            MediaThumbnail(file.absolutePath, Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = !state.busy) { viewModel.select(file) })
                        }
                    }
                    Text("Images are stored locally until deleted. Saved gallery copies are separate.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Generate with ${model.provider}?") },
        text = { Text("Your prompt will be sent to ${model.provider}. Generation may use paid quota. Cancellation may not prevent charges.") },
        confirmButton = { TextButton(onClick = { confirm = false; viewModel.generate(model, account, key, rememberKey, prompt.trim(), ratio) }) { Text("Generate") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Delete this image?") },
        text = { Text("This removes the Studio copy only.") }, confirmButton = { TextButton(onClick = { delete = false; viewModel.deleteSelected() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { delete = false }) { Text("Cancel") } })
    if (viewer) state.selected?.let { MediaImageViewer(it.absolutePath) { viewer = false } }
    if (leaving) AlertDialog(onDismissRequest = { leaving = false }, title = { Text("Leave Image Studio?") },
        text = { Text("The current operation will be cancelled locally. A remote generation may still finish or incur charges.") },
        confirmButton = { TextButton(onClick = { leaving = false; viewModel.cancel(); onBack() }) { Text("Leave") } },
        dismissButton = { TextButton(onClick = { leaving = false }) { Text("Stay") } })
}
