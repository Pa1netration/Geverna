package com.geverna.presentation.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.geverna.R
import com.geverna.data.database.entity.MessageV2
import com.geverna.data.database.entity.effectiveContent
import com.geverna.data.database.entity.effectiveThoughts
import com.geverna.data.model.ClientType
import com.geverna.data.model.CloudModelOption
import com.geverna.data.model.CloudModelPolicy
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import com.geverna.data.model.ModelTask
import com.geverna.data.model.SmartModelCandidate
import com.geverna.data.model.SmartModelPolicy
import com.geverna.presentation.common.SettingItem
import com.geverna.presentation.ui.setup.DownloadedLocalModelOption
import com.geverna.presentation.ui.setup.LocalModelPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MessageActionsSheet(
    canEdit: Boolean,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDismissRequest: () -> Unit
) {
    fun runAction(action: () -> Unit) {
        onDismissRequest()
        action()
    }

    ModalBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.message_actions),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .semantics { heading() }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
            SettingItem(
                title = stringResource(R.string.copy_text),
                onItemClick = { runAction(onCopy) },
                showTrailingIcon = false,
                showLeadingIcon = false
            )
            SettingItem(
                title = stringResource(R.string.edit),
                enabled = canEdit,
                onItemClick = { runAction(onEdit) },
                showTrailingIcon = false,
                showLeadingIcon = false
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun ChatModelDialog(
    platformOrder: List<String>,
    initialModels: Map<String, String>,
    platformNames: Map<String, String>,
    platformClientTypes: Map<String, ClientType> = emptyMap(),
    downloadedLocalModels: List<DownloadedLocalModelOption> = emptyList(),
    configuredModels: Map<String, String> = emptyMap(),
    cloudOptions: Map<String, List<CloudModelOption>> = emptyMap(),
    localModelContextLimits: Map<String, Int> = emptyMap(),
    localThinkingModels: Set<String> = emptySet(),
    draft: String = "",
    recommendationsAllowed: Boolean = false,
    onNavigateToLocalModels: () -> Unit = {},
    onDismissRequest: () -> Unit,
    onConfirmRequest: (Map<String, String>) -> Unit
) {
    val configuration = LocalWindowInfo.current
    val screenWidth = with(LocalDensity.current) { configuration.containerSize.width.toDp() }
    val screenHeight = with(LocalDensity.current) { configuration.containerSize.height.toDp() }
    var models by rememberSaveable(platformOrder, initialModels) {
        mutableStateOf(platformOrder.associateWith { uid -> initialModels[uid].orEmpty() })
    }
    val task = remember(draft) { SmartModelPolicy.classify(draft) }
    val taskLabel = stringResource(when (task) {
        ModelTask.UNSPECIFIED -> R.string.smart_model_task_unspecified
        ModelTask.CODING -> R.string.smart_model_task_coding
        ModelTask.MATHEMATICS -> R.string.smart_model_task_mathematics
        ModelTask.ANALYSIS -> R.string.smart_model_task_analysis
        ModelTask.WRITING -> R.string.smart_model_task_writing
        ModelTask.GENERAL -> R.string.smart_model_task_general
    })

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .widthIn(max = screenWidth - 40.dp)
            .heightIn(max = screenHeight - 80.dp),
        title = { Text(text = stringResource(R.string.chat_models)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.chat_models_description),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = stringResource(R.string.smart_model_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = stringResource(R.string.smart_model_detected_task, taskLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = stringResource(if (recommendationsAllowed) R.string.smart_model_advisory else R.string.smart_model_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                platformOrder.forEach { platformUid ->
                    val platformName = platformNames[platformUid] ?: stringResource(R.string.unknown)
                    val local = platformClientTypes[platformUid] == ClientType.LITERT_LM
                    val currentId = models[platformUid].orEmpty().trim()
                    val candidates = if (local) {
                        downloadedLocalModels.map { option ->
                            SmartModelCandidate(
                                id = option.catalogEntryId,
                                contextTokens = localModelContextLimits[option.catalogEntryId],
                                thinkingHint = option.catalogEntryId in localThinkingModels
                            )
                        }
                    } else {
                        // Only configured models of the same provider, plus the existing chat override.
                        (listOf(currentId, configuredModels[platformUid].orEmpty().trim()) + cloudOptions[platformUid].orEmpty().map { it.id })
                            .filter { it.isNotBlank() }.distinct().map { SmartModelCandidate(it) }
                    }
                    val recommendation = SmartModelPolicy.recommend(
                        task, currentId, candidates, local,
                        recommendationsAllowed && platformUid in configuredModels
                    )
                    if (recommendation != null) {
                        TextButton(
                            onClick = { models = models.toMutableMap().apply { put(platformUid, recommendation.id) } },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Text(stringResource(R.string.smart_model_use_suggestion, platformName, CloudModelPolicy.displayName(recommendation.id, cloudOptions[platformUid].orEmpty())))
                        }
                    }
                    if (local) {
                        Text(
                            text = stringResource(R.string.chat_model_for_platform, platformName),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        LocalModelPicker(
                            models = downloadedLocalModels,
                            selectedCatalogEntryId = models[platformUid].orEmpty(),
                            onModelSelected = { value ->
                                models = models.toMutableMap().apply { put(platformUid, value) }
                            },
                            onNavigateToLocalModels = onNavigateToLocalModels,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    } else {
                        val configured = cloudOptions[platformUid].orEmpty()
                        val choices = (configured + listOfNotNull(currentId.takeIf { it.isNotBlank() && configured.none { row -> row.id == it } }?.let { CloudModelOption(it) }))
                        var menuOpen by remember(platformUid) { mutableStateOf(false) }
                        Text(stringResource(R.string.chat_model_for_platform, platformName), modifier = Modifier.padding(horizontal = 8.dp))
                        Box(Modifier.fillMaxWidth().padding(8.dp)) {
                            OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(CloudModelPolicy.displayName(currentId, choices).ifBlank { "Choose model" } + " ▾")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                choices.forEach { option ->
                                    DropdownMenuItem(text = {
                                        Column {
                                            Text(option.displayName + if (option.id == configured.firstOrNull()?.id) " · Default" else "")
                                            if (option.label.isNotBlank()) Text(option.id, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }, onClick = {
                                        models = models.toMutableMap().apply { put(platformUid, option.id) }
                                        menuOpen = false
                                    })
                                }
                            }
                        }
                        // Preserve existing manual override capability for advanced users.
                        var manual by remember(platformUid) { mutableStateOf(false) }
                        TextButton(onClick = { manual = !manual }) { Text(if (manual) "Hide manual model ID" else "Enter model ID manually") }
                        if (manual) OutlinedTextField(
                            value = models[platformUid].orEmpty(),
                            onValueChange = { value -> models = models.toMutableMap().apply { put(platformUid, value) } },
                            singleLine = true, label = { Text("Model ID") }, modifier = Modifier.fillMaxWidth().padding(8.dp)
                        )
                    }
                }
            }
        },
        onDismissRequest = onDismissRequest,
        confirmButton = {
            val hasBlank = platformOrder.any { models[it].orEmpty().trim().isBlank() }
            TextButton(
                enabled = !hasBlank,
                onClick = {
                    onConfirmRequest(
                        models.mapValues { (_, model) -> model.trim() }
                    )
                }
            ) {
                Text(stringResource(R.string.update_chat_models))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun ChatTitleDialog(
    initialTitle: String,
    onDefaultTitleMode: () -> String?,
    onConfirmRequest: (title: String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val configuration = LocalWindowInfo.current
    val screenWidth = with(LocalDensity.current) { configuration.containerSize.width.toDp() }
    val screenHeight = with(LocalDensity.current) { configuration.containerSize.height.toDp() }
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    val untitledChat = stringResource(R.string.untitled_chat)

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .widthIn(max = screenWidth - 40.dp)
            .heightIn(max = screenHeight - 80.dp),
        title = { Text(text = stringResource(R.string.chat_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 16.dp),
                    value = title,
                    singleLine = true,
                    isError = title.length > 50,
                    supportingText = {
                        if (title.length > 50) {
                            Text(stringResource(R.string.title_length_limit, title.length))
                        }
                    },
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.chat_title)) }
                )
            }
        },
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && title != initialTitle,
                onClick = {
                    onConfirmRequest(title)
                    onDismissRequest()
                }
            ) {
                Text(stringResource(R.string.update))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { title = onDefaultTitleMode.invoke() ?: untitledChat }
            ) {
                Text(text = stringResource(R.string.default_mode))
            }
            TextButton(
                onClick = onDismissRequest
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun UserMessageEditDialog(
    initialQuestion: MessageV2,
    attachments: List<ChatAttachmentDraft>,
    onFileSelected: (String) -> Unit,
    onCopyFailed: () -> Unit,
    onFileRemoved: (String) -> Unit,
    onDismissRequest: () -> Unit,
    onConfirmRequest: (MessageV2) -> Unit
) {
    val configuration = LocalWindowInfo.current
    val screenWidth = with(LocalDensity.current) { configuration.containerSize.width.toDp() }
    val screenHeight = with(LocalDensity.current) { configuration.containerSize.height.toDp() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val questionField = remember(initialQuestion.content) { TextFieldState(initialQuestion.content) }
    val questionFlush = remember { DraftFlushHandle() }
    var questionEdited by remember { mutableStateOf(false) }
    var questionHasText by remember(initialQuestion.content) {
        mutableStateOf(initialQuestion.content.isNotEmpty())
    }
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                val filePath = withContext(Dispatchers.IO) {
                    copyFileToAppDirectory(context, it)
                }
                if (filePath != null) {
                    onFileSelected(filePath)
                } else {
                    onCopyFailed()
                }
            }
        }
    }

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .widthIn(max = screenWidth - 40.dp)
            .heightIn(max = screenHeight - 80.dp),
        title = { Text(text = stringResource(R.string.edit_question)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.user_message),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                BoundedDraftEditor(
                    state = questionField,
                    enabled = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    maxHeight = 220.dp,
                    flushHandle = questionFlush,
                    onHasTextChange = { questionHasText = it },
                    onUserEdit = { questionEdited = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
                AttachmentEditorSection(
                    attachments = attachments,
                    onAttachFileClick = { filePickerLauncher.launch("image/*") },
                    onFileRemoved = onFileRemoved
                )
            }
        },
        onDismissRequest = onDismissRequest,
        confirmButton = {
            val hasPendingOrFailedAttachments = attachments.any { it.status != ChatAttachmentDraft.Status.Ready }
            TextButton(
                enabled = !hasPendingOrFailedAttachments &&
                    (questionHasText || attachments.isNotEmpty()) &&
                    (
                        questionEdited ||
                            attachments.mapNotNull { it.attachment } != initialQuestion.attachments
                        ),
                onClick = {
                    questionFlush.flush(questionField)
                    onConfirmRequest(initialQuestion.copy(content = questionField.text.toString()))
                }
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun AssistantMessageEditDialog(
    initialMessage: MessageV2,
    attachments: List<ChatAttachmentDraft>,
    onFileSelected: (String) -> Unit,
    onCopyFailed: () -> Unit,
    onFileRemoved: (String) -> Unit,
    onDismissRequest: () -> Unit,
    onConfirmRequest: (MessageV2, String) -> Unit
) {
    val configuration = LocalWindowInfo.current
    val screenWidth = with(LocalDensity.current) { configuration.containerSize.width.toDp() }
    val screenHeight = with(LocalDensity.current) { configuration.containerSize.height.toDp() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val responseField = remember(initialMessage.effectiveContent()) {
        TextFieldState(initialMessage.effectiveContent())
    }
    val thoughtsField = remember(initialMessage.effectiveThoughts()) {
        TextFieldState(initialMessage.effectiveThoughts())
    }
    val responseFlush = remember { DraftFlushHandle() }
    val thoughtsFlush = remember { DraftFlushHandle() }
    var responseEdited by remember { mutableStateOf(false) }
    var thoughtsEdited by remember { mutableStateOf(false) }
    var responseHasText by remember(initialMessage.effectiveContent()) {
        mutableStateOf(initialMessage.effectiveContent().isNotEmpty())
    }
    var thoughtsHasText by remember(initialMessage.effectiveThoughts()) {
        mutableStateOf(initialMessage.effectiveThoughts().isNotEmpty())
    }
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                val filePath = withContext(Dispatchers.IO) {
                    copyFileToAppDirectory(context, it)
                }
                if (filePath != null) {
                    onFileSelected(filePath)
                } else {
                    onCopyFailed()
                }
            }
        }
    }

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .widthIn(max = screenWidth - 40.dp)
            .heightIn(max = screenHeight - 80.dp),
        title = { Text(text = stringResource(R.string.edit_assistant_message)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.assistant_message),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                BoundedDraftEditor(
                    state = responseField,
                    enabled = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    maxHeight = 220.dp,
                    flushHandle = responseFlush,
                    onHasTextChange = { responseHasText = it },
                    onUserEdit = { responseEdited = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
                Text(
                    text = stringResource(R.string.assistant_thoughts),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                BoundedDraftEditor(
                    state = thoughtsField,
                    enabled = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    maxHeight = 160.dp,
                    flushHandle = thoughtsFlush,
                    onHasTextChange = { thoughtsHasText = it },
                    onUserEdit = { thoughtsEdited = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
                AttachmentEditorSection(
                    attachments = attachments,
                    onAttachFileClick = { filePickerLauncher.launch("image/*") },
                    onFileRemoved = onFileRemoved
                )
            }
        },
        onDismissRequest = onDismissRequest,
        confirmButton = {
            val hasPendingOrFailedAttachments = attachments.any { it.status != ChatAttachmentDraft.Status.Ready }
            TextButton(
                enabled = !hasPendingOrFailedAttachments &&
                    (responseHasText || thoughtsHasText || attachments.isNotEmpty()) &&
                    (
                        responseEdited ||
                            thoughtsEdited ||
                            attachments.mapNotNull { it.attachment } != initialMessage.attachments
                        ),
                onClick = {
                    responseFlush.flush(responseField)
                    thoughtsFlush.flush(thoughtsField)
                    onConfirmRequest(
                        initialMessage.copy(content = responseField.text.toString()),
                        thoughtsField.text.toString()
                    )
                }
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun AttachmentEditorSection(
    attachments: List<ChatAttachmentDraft>,
    onAttachFileClick: () -> Unit,
    onFileRemoved: (String) -> Unit
) {
    if (attachments.isNotEmpty()) {
        FileThumbnailRow(
            selectedAttachments = attachments,
            onFileRemoved = onFileRemoved
        )
    }
    TextButton(
        modifier = Modifier.padding(horizontal = 12.dp),
        onClick = onAttachFileClick
    ) {
        Text(text = stringResource(R.string.attach_file))
    }
}
