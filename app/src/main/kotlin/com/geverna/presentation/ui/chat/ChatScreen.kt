package com.geverna.presentation.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.graphics.Color
import com.geverna.presentation.theme.AuroraSend
import com.geverna.presentation.theme.ProviderChip

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider.getUriForFile
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geverna.R
import com.geverna.data.database.entity.ACTIVE_REVISION_LATEST
import com.geverna.data.database.entity.AgentRun
import com.geverna.data.database.entity.AgentRunStatus
import com.geverna.data.database.entity.ChatRoomV2
import com.geverna.data.database.entity.MessageV2
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.database.entity.ToolEvent
import com.geverna.data.database.entity.effectiveContent
import com.geverna.data.database.entity.effectiveRunId
import com.geverna.data.database.entity.effectiveThoughts
import com.geverna.data.database.entity.effectiveTimeline
import com.geverna.data.model.ThinkingEffortControlState
import com.geverna.data.model.CloudModelPolicy
import com.geverna.data.repository.CloudModelStore
import com.geverna.data.model.thinkingEffortControlState
import com.geverna.util.isAssistantErrorMessage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chatViewModel: ChatViewModel = hiltViewModel(),
    onBackAction: () -> Unit,
    onNavigateToLocalModels: () -> Unit = {},
    onNavigateToImageStudio: () -> Unit = {},
    onNavigateToBranch: (ChatRoomV2) -> Unit = {}
) {
    val containerSize = LocalWindowInfo.current.containerSize
    val screenWidthDp = with(LocalDensity.current) { containerSize.width.toDp() }
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboard.current
    val systemChatMargin = 32.dp
    val maximumUserChatBubbleWidth = (screenWidthDp - systemChatMargin) * 0.8F
    val maximumOpponentChatBubbleWidth = screenWidthDp - systemChatMargin
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val chatRoom by chatViewModel.chatRoom.collectAsStateWithLifecycle()
    val pluginSelection by chatViewModel.pluginSelection.collectAsStateWithLifecycle()
    val groupedMessages by chatViewModel.groupedMessages.collectAsStateWithLifecycle()
    val listState = rememberChatListState(groupedMessages.userMessages.size)
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    var isFollowingBottom by remember { mutableStateOf(true) }
    val agentRunsById by chatViewModel.agentRunsById.collectAsStateWithLifecycle()
    val runNoticesById by chatViewModel.runNoticesById.collectAsStateWithLifecycle()
    val toolEventsByRun by chatViewModel.toolEventsByRun.collectAsStateWithLifecycle()
    val indexStates by chatViewModel.indexStates.collectAsStateWithLifecycle()
    val loadingStates by chatViewModel.loadingStates.collectAsStateWithLifecycle()
    val isChatTitleDialogOpen by chatViewModel.isChatTitleDialogOpen.collectAsStateWithLifecycle()
    val isChatModelDialogOpen by chatViewModel.isChatModelDialogOpen.collectAsStateWithLifecycle()
    val chatContextState by chatViewModel.chatContextState.collectAsStateWithLifecycle()
    val summaryPreview by chatViewModel.summaryPreview.collectAsStateWithLifecycle()
    summaryPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = chatViewModel::dismissSummaryPreview,
            title = { Text(stringResource(R.string.chat_summary_title)) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(stringResource(R.string.chat_summary_details, preview.model, preview.coveredTurns), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(R.string.chat_summary_disclaimer), style = MaterialTheme.typography.bodySmall)
                    Text(preview.text)
                }
            },
            confirmButton = {
                TextButton(onClick = chatViewModel::dismissSummaryPreview) { Text(stringResource(R.string.close)) }
            }
        )
    }
    val isContextBusy by chatViewModel.isContextBusy.collectAsStateWithLifecycle()
    var isContextPlatformPickerOpen by rememberSaveable { mutableStateOf(false) }
    val messageEditSession by chatViewModel.messageEditSession.collectAsStateWithLifecycle()
    val isSelectTextSheetOpen by chatViewModel.isSelectTextSheetOpen.collectAsStateWithLifecycle()
    val selectedAttachments by chatViewModel.selectedAttachments.collectAsStateWithLifecycle()
    val attachmentNotice by chatViewModel.attachmentNotice.collectAsStateWithLifecycle()
    val needsLocalNetworkAccess by chatViewModel.needsLocalNetworkAccess.collectAsStateWithLifecycle()
    val appEnabledPlatforms by chatViewModel.enabledPlatformsInApp.collectAsStateWithLifecycle()
    val mediaCatalog by chatViewModel.catalogEntries.collectAsStateWithLifecycle()
    val appAllPlatforms by chatViewModel.platformsInApp.collectAsStateWithLifecycle()
    val chatPlatformModels by chatViewModel.chatPlatformModels.collectAsStateWithLifecycle()
    val downloadedLocalModels by chatViewModel.downloadedLocalModels.collectAsStateWithLifecycle()
    val enabledPlatformLookup = remember(appEnabledPlatforms) { appEnabledPlatforms.associateBy { it.uid } }
    val canUseChat = (chatViewModel.enabledPlatformsInChat.toSet() - appEnabledPlatforms.map { it.uid }.toSet()).isEmpty()
    val isIdle = loadingStates.all { it == ChatViewModel.LoadingState.Idle } && !isContextBusy
    val context = LocalContext.current
    var cloudModelRefresh by remember { mutableStateOf(0) }
    val cloudOptions = remember(appAllPlatforms, cloudModelRefresh) {
        val store = CloudModelStore(context)
        appAllPlatforms.filter { it.compatibleType != com.geverna.data.model.ClientType.LITERT_LM }
            .associate { it.uid to store.load(it.uid, it.model) }
    }
    val lastMessageIndex = groupedMessages.userMessages.lastIndex
    var branchPoint by remember { mutableStateOf<Int?>(null) }
    branchPoint?.let { messageId ->
        AlertDialog(
            onDismissRequest = { branchPoint = null },
            title = { Text("Branch conversation") },
            text = { Text("Create a separate chat containing this turn and all earlier turns? Your original chat stays unchanged.") },
            confirmButton = {
                TextButton(enabled = isIdle, onClick = {
                    branchPoint = null
                    chatViewModel.branchConversation(messageId, onNavigateToBranch)
                }) { Text("Create branch") }
            },
            dismissButton = { TextButton(onClick = { branchPoint = null }) { Text("Cancel") } }
        )
    }
    var memoryCandidate by remember { mutableStateOf<com.geverna.data.memory.MemorySuggestions.Candidate?>(null) }
    memoryCandidate?.let { candidate ->
        MemorySuggestionDialog(candidate = candidate, onDismiss = { memoryCandidate = null })
    }
    var requestedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var sendAfterNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var sendAfterLocalNetworkPermission by rememberSaveable { mutableStateOf(false) }
    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && sendAfterLocalNetworkPermission) {
            chatViewModel.askQuestion()
            focusManager.clearFocus()
        } else if (!granted) {
            Toast.makeText(context, R.string.local_network_permission_required, Toast.LENGTH_SHORT).show()
        }
        sendAfterLocalNetworkPermission = false
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        requestedNotificationPermission = true
        if (sendAfterNotificationPermission) {
            if (needsLocalNetworkAccess &&
                Build.VERSION.SDK_INT >= 37 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
            ) {
                sendAfterLocalNetworkPermission = true
                localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            } else {
                chatViewModel.askQuestion()
                focusManager.clearFocus()
            }
        }
        sendAfterNotificationPermission = false
    }

    val scope = rememberCoroutineScope()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        chatViewModel.refreshLocalNetworkRequirement()
        chatViewModel.refreshComposerPluginSelection()
        cloudModelRefresh += 1
    }

    LaunchedEffect(isUserDragging, listState.isScrollInProgress, listState.canScrollForward, listState.lastScrolledBackward) {
        isFollowingBottom = nextFollowBottom(
            isFollowing = isFollowingBottom,
            isUserScrolling = isUserDragging || listState.isScrollInProgress,
            isScrollingAway = listState.lastScrolledBackward,
            canScrollForward = listState.canScrollForward
        )
    }

    // Do not re-enable following on history changes while the user reads older turns.
    ChatBottomAutoScroller(
        listState = listState,
        isEnabled = shouldAutoScrollToBottom(
            isFollowing = isFollowingBottom,
            isUserDragging = isUserDragging,
            isScrollInProgress = listState.isScrollInProgress,
            isScrollingAway = listState.lastScrolledBackward
        )
    )

    LaunchedEffect(attachmentNotice) {
        attachmentNotice?.let { notice ->
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            chatViewModel.consumeAttachmentNotice()
        }
    }

    Scaffold(
        modifier = Modifier
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { focusManager.clearFocus() },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ChatTopBar(
                chatRoom.title,
                chatRoom.id > 0,
                chatViewModel.enabledPlatformsInChat.isNotEmpty(),
                onBackAction,
                scrollBehavior,
                chatViewModel::openChatTitleDialog,
                chatViewModel::openChatModelDialog,
                onExportChatItemClick = { exportChat(context, chatViewModel) },
                onChatContextItemClick = {
                    val selected = chatViewModel.enabledPlatformsInChat
                    if (selected.size == 1) {
                        chatViewModel.openChatContextSettings(selected.single())
                    } else {
                        isContextPlatformPickerOpen = true
                    }
                },
                providerName = chatRoom.enabledPlatform.singleOrNull()?.let { uid -> appAllPlatforms.firstOrNull { it.uid == uid }?.name }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState
                ) {
                    groupedMessages.userMessages.forEachIndexed { index, message ->
                        val pairKey = chatMessagePairKey(message, index)
                        val selected = groupedMessages.assistantMessages.getOrNull(index)?.getOrNull(indexStates.getOrElse(index) { 0 })
                        val answer = selected?.effectiveContent().orEmpty()
                        val split = !fitsDirectTextField(answer) || hasArtifactFence(answer) || com.geverna.data.network.hasChatOutputImage(answer)
                        val renderPair: @Composable (Int) -> Unit = { section ->
                            ChatMessagePair(
                                messageIndex = index,
                                message = message,
                                assistantMessages = groupedMessages.assistantMessages.getOrNull(index) ?: emptyList(),
                                agentRunsById = agentRunsById,
                                runNoticesById = runNoticesById,
                                toolEventsByRun = toolEventsByRun,
                                platformIndexState = indexStates.getOrElse(index) { 0 },
                                loadingStates = loadingStates,
                                enabledPlatformsInChat = chatViewModel.enabledPlatformsInChat,
                                enabledPlatformLookup = enabledPlatformLookup,
                                canUseChat = canUseChat,
                                isIdle = isIdle,
                                isActiveMessage = index == lastMessageIndex,
                                maximumUserChatBubbleWidth = maximumUserChatBubbleWidth,
                                maximumOpponentChatBubbleWidth = maximumOpponentChatBubbleWidth,
                                onEditQuestion = chatViewModel::openUserMessageEditDialog,
                                onEditAssistant = chatViewModel::openAssistantMessageEditDialog,
                                onCopyText = { copiedText ->
                                    scope.launch {
                                        clipboardManager.setClipEntry(ClipEntry(ClipData.newPlainText(copiedText, copiedText)))
                                    }
                                },
                                onPlatformClick = chatViewModel::updateChatPlatformIndex,
                                onSelectText = chatViewModel::openSelectTextSheet,
                                onRetry = chatViewModel::retryChat,
                                onShowPreviousRevision = chatViewModel::showPreviousAssistantRevision,
                                onShowNextRevision = chatViewModel::showNextAssistantRevision,
                                onMemorySuggestion = { memoryCandidate = it },
                                onBranch = { branchPoint = it },
                                section = section
                            )
                        }
                        item(key = pairKey) { renderPair(if (split) 1 else 0) }
                        if (split) {
                            val slices = answerSlices(answer)
                            items(count = slices.size, key = { part -> "$pairKey-answer-${indexStates.getOrElse(index) { 0 }}-${selected?.activeRevisionIndex}-$part" }) { part ->
                                val slice = slices[part]
                                val bodyModifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp)
                                if (slice.artifact?.kind == "document") ChatDocumentExportCard(slice.artifact.source, modifier = bodyModifier)
                                else if (slice.artifact != null) ChatArtifactCard(slice.artifact, modifier = bodyModifier)
                                else if (slice.inferredChart != null) Box(bodyModifier) { ChatVisualView(slice.inferredChart) }
                                else if (slice.pendingArtifact) {
                                    val streaming = index == lastMessageIndex && loadingStates.getOrElse(indexStates.getOrElse(index) { 0 }) { ChatViewModel.LoadingState.Idle } == ChatViewModel.LoadingState.Loading
                                    Column(bodyModifier) {
                                        Text(if (streaming) "Generating artifact…" else "Incomplete artifact · source only", style = MaterialTheme.typography.labelMedium)
                                        ArtifactSourceChunk(slice.displayCode ?: slice.text, slice.codeLanguage, Modifier.fillMaxWidth())
                                    }
                                }
                                else if (slice.outputImage != null) ChatOutputImageCard(slice.outputImage, modifier = bodyModifier)
                                else if (slice.markdown) ChatMarkdown(content = slice.text, contentIdentity = "$pairKey-answer-$part", modifier = bodyModifier)
                                else if (slice.sourceCode) ArtifactSourceChunk(slice.displayCode ?: slice.text, slice.codeLanguage, bodyModifier)
                                else Text(slice.text, modifier = bodyModifier, style = MaterialTheme.typography.bodyLarge)
                            }
                            item(key = "$pairKey-footer") { renderPair(2) }
                        }
                    }
                    if (groupedMessages.userMessages.isNotEmpty()) {
                        item(key = "chat-bottom-anchor") {
                            Spacer(Modifier.size(1.dp))
                        }
                    }
                }

                if (groupedMessages.userMessages.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(R.drawable.aurora_logo),
                            contentDescription = null,
                            modifier = Modifier.size(76.dp)
                        )
                        Text(
                            text = stringResource(R.string.geverna_chat_welcome),
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 20.dp)
                        )
                        Text(
                            text = stringResource(R.string.geverna_chat_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }

                if (!isFollowingBottom && listState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 16.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        ScrollToBottomButton {
                            scope.launch {
                                listState.animateScrollToLatestChatMessage()
                                isFollowingBottom = true
                            }
                        }
                    }
                }
            }

            val effortPlatforms = chatViewModel.enabledPlatformsInChat.mapNotNull { uid ->
                appAllPlatforms.find { it.uid == uid }?.let { platform ->
                    resolvePlatformModel(platform, chatPlatformModels)
                }
            }
            ChatInputBox(
                inputState = chatViewModel.question,
                onPersistDraft = chatViewModel::persistComposerDraft,
                modelSummary = effortPlatforms.joinToString(" / ") { platform ->
                    val modelLabel = if (platform.compatibleType == com.geverna.data.model.ClientType.LITERT_LM)
                        downloadedLocalModels.firstOrNull { it.catalogEntryId == platform.model }?.displayName ?: platform.model
                    else CloudModelPolicy.displayName(platform.model, cloudOptions[platform.uid].orEmpty())
                    platform.name + " · " + modelLabel
                },
                modelMenu = {
                    ChatModelMenu(
                        expanded = isChatModelDialogOpen && isIdle,
                        platformOrder = effortPlatforms.map { it.uid },
                        currentModels = effortPlatforms.associate { it.uid to it.model },
                        platformNames = effortPlatforms.associate { it.uid to it.name },
                        platformClientTypes = effortPlatforms.associate { it.uid to it.compatibleType },
                        downloadedLocalModels = downloadedLocalModels,
                        cloudOptions = cloudOptions,
                        onDismissRequest = chatViewModel::closeChatModelDialog,
                        onSelected = { uid, model -> chatViewModel.updateChatPlatformModels(mapOf(uid to model)) }
                    )
                },
                onSelectModels = chatViewModel::openChatModelDialog,
                modelSelectionEnabled = isIdle && chatViewModel.enabledPlatformsInChat.isNotEmpty(),
                onOpenImageStudio = onNavigateToImageStudio,
                pluginControl = {
                    ComposerPluginControl(
                        selection = pluginSelection,
                        enabled = isIdle,
                        load = chatViewModel::composerPlugins,
                        select = chatViewModel::selectPlugin
                    )
                },
                chatEnabled = canUseChat,
                sendButtonEnabled = isIdle,
                isRunning = !isIdle,
                thinkingEffortState = if (chatRoom.id < 0) {
                    null
                } else {
                    thinkingEffortControlState(effortPlatforms, chatRoom.thinkingEffort)
                },
                onThinkingEffortSelected = chatViewModel::updateThinkingEffort,
                selectedAttachments = selectedAttachments,
                mediaNotice = if (effortPlatforms.any { it.compatibleType != com.geverna.data.model.ClientType.LITERT_LM })
                    "Images and conversation history may be sent to selected cloud providers."
                else "Images are processed by the selected local model. Enabled plugins may still use the network.",
                visionNotice = effortPlatforms.firstNotNullOfOrNull { com.geverna.data.agent.provider.cloudVisionBlockReason(it, true) } ?: effortPlatforms.filter { it.compatibleType == com.geverna.data.model.ClientType.LITERT_LM && mediaCatalog.firstOrNull { entry -> entry.id == it.model }?.capabilities?.vision != true }.takeIf { it.isNotEmpty() }?.joinToString { it.name }?.let { "Image support unavailable: $it" },
                onCopyFailed = chatViewModel::notifyAttachmentCopyFailed,
                onFileSelected = { filePath -> chatViewModel.addSelectedFile(filePath) },
                onFileRemoved = { filePath -> chatViewModel.removeSelectedFile(filePath) },
                onCancelButtonClick = chatViewModel::cancelActiveRuns
            ) {
                isFollowingBottom = true
                if (!requestedNotificationPermission &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    sendAfterNotificationPermission = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (needsLocalNetworkAccess &&
                    Build.VERSION.SDK_INT >= 37 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
                ) {
                    sendAfterLocalNetworkPermission = true
                    localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                } else {
                    chatViewModel.askQuestion()
                    focusManager.clearFocus()
                }
            }
        }

        if (isChatTitleDialogOpen) {
            ChatTitleDialog(
                initialTitle = chatRoom.title,
                onDefaultTitleMode = chatViewModel::generateDefaultChatTitle,
                onConfirmRequest = { title -> chatViewModel.updateChatTitle(title) },
                onDismissRequest = chatViewModel::closeChatTitleDialog
            )
        }

        if (isContextPlatformPickerOpen) {
            ChatContextPlatformPicker(
                platforms = appAllPlatforms.filter { it.uid in chatViewModel.enabledPlatformsInChat },
                onSelect = { uid ->
                    isContextPlatformPickerOpen = false
                    chatViewModel.openChatContextSettings(uid)
                },
                onDismiss = { isContextPlatformPickerOpen = false }
            )
        }
        chatContextState?.let { state ->
            ChatContextDialog(
                platformName = state.platform.name,
                model = state.settings.model,
                contextWindowTokens = state.settings.overrideContextWindowTokens,
                detectedContextWindowTokens = state.settings.detectedContextWindowTokens,
                resumableReplies = state.settings.resumableReplies,
                supportsResumableReplies = state.settings.supportsResumableReplies,
                canCompact = chatRoom.id > 0 && isIdle && state.settings.canCompact,
                maxContextWindowTokens = state.settings.detectedContextWindowTokens.takeIf {
                    state.platform.compatibleType == com.geverna.data.model.ClientType.LITERT_LM
                },
                onConfirm = chatViewModel::saveChatContextSettings,
                onDismiss = chatViewModel::closeChatContextSettings
            )
        }
        messageEditSession?.let { session ->
            when (session.role) {
                ChatViewModel.MessageEditRole.USER -> {
                    UserMessageEditDialog(
                        initialQuestion = session.message,
                        attachments = session.attachments,
                        onFileSelected = chatViewModel::addMessageEditFile,
                        onCopyFailed = chatViewModel::notifyAttachmentCopyFailed,
                        onFileRemoved = chatViewModel::removeMessageEditFile,
                        onDismissRequest = chatViewModel::discardMessageEditDialog,
                        onConfirmRequest = { question ->
                            if (chatViewModel.saveUserMessageEdit(question, session.attachments)) {
                                chatViewModel.finishMessageEditDialog()
                            }
                        }
                    )
                }

                ChatViewModel.MessageEditRole.ASSISTANT -> {
                    AssistantMessageEditDialog(
                        initialMessage = session.message,
                        attachments = session.attachments,
                        onFileSelected = chatViewModel::addMessageEditFile,
                        onCopyFailed = chatViewModel::notifyAttachmentCopyFailed,
                        onFileRemoved = chatViewModel::removeMessageEditFile,
                        onDismissRequest = chatViewModel::discardMessageEditDialog,
                        onConfirmRequest = { message, thoughts ->
                            if (chatViewModel.saveAssistantMessageEdit(message, thoughts, session.attachments)) {
                                chatViewModel.finishMessageEditDialog()
                            }
                        }
                    )
                }
            }
        }

        if (isSelectTextSheetOpen) {
            val selectedText by chatViewModel.selectedText.collectAsStateWithLifecycle()
            ModalBottomSheet(onDismissRequest = chatViewModel::closeSelectTextSheet) {
                SelectableMessageText(
                    text = selectedText,
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatMessagePair(
    messageIndex: Int,
    message: MessageV2,
    assistantMessages: List<MessageV2>,
    agentRunsById: Map<String, AgentRun>,
    runNoticesById: Map<String, List<ChatRunNotice>>,
    toolEventsByRun: Map<String, List<ToolEvent>>,
    platformIndexState: Int,
    loadingStates: List<ChatViewModel.LoadingState>,
    enabledPlatformsInChat: List<String>,
    enabledPlatformLookup: Map<String, PlatformV2>,
    canUseChat: Boolean,
    isIdle: Boolean,
    isActiveMessage: Boolean,
    maximumUserChatBubbleWidth: Dp,
    maximumOpponentChatBubbleWidth: Dp,
    onEditQuestion: (MessageV2) -> Unit,
    onEditAssistant: (Int, Int) -> Unit,
    onCopyText: (String) -> Unit,
    onPlatformClick: (Int, Int) -> Unit,
    onSelectText: (String) -> Unit,
    onRetry: (Int, Int) -> Unit,
    onShowPreviousRevision: (Int, Int) -> Unit,
    onShowNextRevision: (Int, Int) -> Unit,
    onMemorySuggestion: (com.geverna.data.memory.MemorySuggestions.Candidate) -> Unit,
    onBranch: (Int) -> Unit,
    section: Int = 0
) {
    val selectedAssistantMessage = assistantMessages.getOrNull(platformIndexState)
    val assistantContent = selectedAssistantMessage?.effectiveContent() ?: ""
    val assistantThoughts = selectedAssistantMessage?.effectiveThoughts() ?: ""
    val assistantTimeline = selectedAssistantMessage?.effectiveTimeline().orEmpty()
    val selectedRunId = selectedAssistantMessage?.effectiveRunId()
    val agentRun = selectedRunId?.let(agentRunsById::get)
    val toolEvents = selectedRunId?.let(toolEventsByRun::get).orEmpty()
    val canShowPreviousRevision = selectedAssistantMessage?.let { assistantMessage ->
        assistantMessage.revisions.isNotEmpty() &&
            assistantMessage.activeRevisionIndex < assistantMessage.revisions.lastIndex
    } ?: false
    val canShowNextRevision = selectedAssistantMessage?.let { assistantMessage ->
        assistantMessage.revisions.isNotEmpty() &&
            assistantMessage.activeRevisionIndex != ACTIVE_REVISION_LATEST
    } ?: false
    val selectedPlatformUid = enabledPlatformsInChat.getOrElse(platformIndexState) { "" }
    val isCurrentPlatformLoading =
        loadingStates.getOrElse(platformIndexState) { ChatViewModel.LoadingState.Idle } == ChatViewModel.LoadingState.Loading
    val canEdit = canUseChat && isIdle
    val canRetry = canUseChat && isActiveMessage && !isCurrentPlatformLoading
    val isError = agentRun?.status == AgentRunStatus.FAILED && isAssistantErrorMessage(assistantContent)

    Column(modifier = Modifier.fillMaxWidth()) {
        if (section != 2) Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            UserChatBubble(
                modifier = Modifier.widthIn(max = maximumUserChatBubbleWidth),
                text = message.content,
                files = message.attachments.map { it.filePathForDisplay },
                contentIdentity = chatMessagePairKey(message, messageIndex),
                canEdit = canEdit,
                onCopyClick = { onCopyText(message.content) },
                onEditClick = { onEditQuestion(message) }
            )
            if (isIdle && message.id > 0) {
                TextButton(onClick = { onBranch(message.id) }) { Text("Branch from this turn") }
            }
            if (isActiveMessage && isIdle) {
                val suggestion = remember(message.content) { com.geverna.data.memory.MemorySuggestions.suggest(message.content) }
                if (suggestion != null) {
                    TextButton(onClick = { onMemorySuggestion(suggestion) }) { Text("Review memory suggestion") }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (section != 2) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GevernaIcon(
                    loading = shouldShowReplyLoadingIndicator(
                        isActiveMessage = isActiveMessage,
                        loadingStates = loadingStates
                    )
                )
                if (enabledPlatformsInChat.size <= 1) {
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                }
                if (enabledPlatformsInChat.size > 1) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        enabledPlatformsInChat.forEachIndexed { platformIndex, uid ->
                            PlatformButton(
                                name = enabledPlatformLookup[uid]?.name ?: stringResource(R.string.unknown),
                                selected = platformIndexState == platformIndex,
                                onPlatformClick = { onPlatformClick(messageIndex, platformIndex) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }
            }
            OpponentChatBubble(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .widthIn(max = maximumOpponentChatBubbleWidth),
                canEdit = canEdit,
                canRetry = canRetry,
                isLoading = isActiveMessage && isCurrentPlatformLoading,
                isError = isError,
                text = assistantContent,
                thoughts = assistantThoughts,
                timeline = assistantTimeline,
                attachments = selectedAssistantMessage?.attachments.orEmpty().map { it.filePathForDisplay },
                agentRun = agentRun,
                runNotices = selectedRunId?.let(runNoticesById::get).orEmpty(),
                toolEvents = toolEvents,
                contentIdentity = "$messageIndex:$selectedPlatformUid:${selectedRunId.orEmpty()}:${selectedAssistantMessage?.activeRevisionIndex}",
                revisionIndexLabel = selectedAssistantMessage?.let { assistantMessage ->
                    val totalRevisions = assistantMessage.revisions.size + 1
                    if (assistantMessage.activeRevisionIndex == ACTIVE_REVISION_LATEST) {
                        stringResource(
                            R.string.revision_counter,
                            totalRevisions,
                            totalRevisions
                        )
                    } else {
                        stringResource(
                            R.string.revision_counter,
                            assistantMessage.revisions.size - assistantMessage.activeRevisionIndex,
                            totalRevisions
                        )
                    }
                },
                // Switching revisions saves a chat snapshot, which must not run while a send is pending.
                canShowPreviousRevision = isIdle && canShowPreviousRevision,
                canShowNextRevision = isIdle && canShowNextRevision,
                onCopyClick = { onCopyText(assistantContent) },
                onSelectClick = { onSelectText(assistantContent) },
                onViewFull = onSelectText,
                onRetryClick = { onRetry(messageIndex, platformIndexState) },
                onEditClick = { onEditAssistant(messageIndex, platformIndexState) },
                onShowPreviousRevision = { onShowPreviousRevision(messageIndex, platformIndexState) },
                onShowNextRevision = { onShowNextRevision(messageIndex, platformIndexState) },
                section = section
            )
        }
    }
}

private fun chatMessagePairKey(message: MessageV2, index: Int): String = "turn-${message.createdAt}-$index"

internal fun shouldShowReplyLoadingIndicator(
    isActiveMessage: Boolean,
    loadingStates: List<ChatViewModel.LoadingState>
): Boolean = isActiveMessage && loadingStates.any { it == ChatViewModel.LoadingState.Loading }

@Composable
internal fun rememberChatListState(messageCount: Int): LazyListState = key(messageCount > 0) {
    rememberLazyListState(initialFirstVisibleItemIndex = messageCount)
}

@Composable
internal fun ChatBottomAutoScroller(
    listState: LazyListState,
    isEnabled: Boolean
) {
    LaunchedEffect(listState, isEnabled) {
        if (!isEnabled) return@LaunchedEffect

        snapshotFlow { listState.layoutInfo }
            .collectLatest { layoutInfo ->
                val latestItemIndex = layoutInfo.totalItemsCount - 1
                if (latestItemIndex >= 0 && !listState.isScrollInProgress && listState.canScrollForward) {
                    // Use normal scroll mutation (user input wins), never requestScrollToItem:
                    // a pending remeasure request can cancel an ongoing gesture/fling.
                    listState.scrollToItem(latestItemIndex)
                }
            }
    }
}

internal suspend fun LazyListState.animateScrollToLatestChatMessage() {
    val latestItemIndex = layoutInfo.totalItemsCount - 1
    if (latestItemIndex >= 0) {
        animateScrollToItem(latestItemIndex)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ChatTopBar(
    title: String,
    isMenuItemEnabled: Boolean,
    isModelItemEnabled: Boolean,
    onBackAction: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    onChatTitleItemClick: () -> Unit,
    onChatModelItemClick: () -> Unit,
    onExportChatItemClick: () -> Unit,
    onChatContextItemClick: () -> Unit,
    providerName: String? = null
) {
    var isDropDownMenuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                providerName?.let { ProviderChip(it, modifier = Modifier.widthIn(max = 110.dp)) }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBackAction
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.go_back))
            }
        },
        actions = {
            IconButton(
                enabled = isModelItemEnabled,
                onClick = onChatModelItemClick
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = R.drawable.ic_model),
                    contentDescription = stringResource(R.string.chat_models)
                )
            }
            IconButton(
                onClick = { isDropDownMenuExpanded = isDropDownMenuExpanded.not() }
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.options))
            }

            ChatDropdownMenu(
                isDropdownMenuExpanded = isDropDownMenuExpanded,
                isMenuItemEnabled = isMenuItemEnabled,
                onDismissRequest = { isDropDownMenuExpanded = false },
                onChatTitleItemClick = {
                    onChatTitleItemClick.invoke()
                    isDropDownMenuExpanded = false
                },
                onExportChatItemClick = onExportChatItemClick,
                onChatContextItemClick = onChatContextItemClick
            )
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
fun ChatDropdownMenu(
    isDropdownMenuExpanded: Boolean,
    isMenuItemEnabled: Boolean,
    onDismissRequest: () -> Unit,
    onChatTitleItemClick: () -> Unit,
    onExportChatItemClick: () -> Unit,
    onChatContextItemClick: () -> Unit = {}
) {
    DropdownMenu(
        modifier = Modifier.wrapContentSize(),
        expanded = isDropdownMenuExpanded,
        onDismissRequest = onDismissRequest
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.chat_context_title)) },
            onClick = {
                onChatContextItemClick()
                onDismissRequest()
            }
        )
        DropdownMenuItem(
            enabled = isMenuItemEnabled,
            text = { Text(text = stringResource(R.string.update_chat_title)) },
            onClick = onChatTitleItemClick
        )
        /* Export Chat */
        DropdownMenuItem(
            enabled = isMenuItemEnabled,
            text = { Text(text = stringResource(R.string.export_chat)) },
            onClick = {
                onExportChatItemClick()
                onDismissRequest()
            }
        )
    }
}

private fun exportChat(context: Context, chatViewModel: ChatViewModel) {
    try {
        val (fileName, fileContent) = chatViewModel.exportChat(
            toolTraceLabels = context.toolTraceLabels(),
            legacyOrderNotice = context.getString(R.string.legacy_assistant_order_unavailable)
        )
        val file = File(context.getExternalFilesDir(null), fileName)
        file.writeText(fileContent)
        val uri = getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Chat Export").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resInfo = context.packageManager.queryIntentActivities(chooser, PackageManager.MATCH_DEFAULT_ONLY)
        resInfo.forEach { res ->
            context.grantUriPermission(res.activityInfo.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    } catch (e: Exception) {
        Log.e("ChatExport", "Failed to export chat", e)
        Toast.makeText(context, "Failed to export chat", Toast.LENGTH_SHORT).show()
    }
}

private fun Context.toolTraceLabels(): ToolTraceLabels = ToolTraceLabels(
    expandToolTrace = getString(R.string.tool_trace_expand_content_description),
    collapseToolTrace = getString(R.string.tool_trace_collapse_content_description),
    expand = getString(R.string.tool_trace_expand),
    collapse = getString(R.string.tool_trace_collapse),
    call = getString(R.string.tool_trace_call_singular),
    calls = getString(R.string.tool_trace_call_plural),
    running = getString(R.string.tool_trace_status_running),
    failed = getString(R.string.tool_trace_status_failed),
    completedWithErrors = getString(R.string.tool_trace_status_completed_with_errors),
    canceled = getString(R.string.tool_trace_status_canceled),
    completed = getString(R.string.tool_trace_status_completed),
    status = getString(R.string.tool_trace_status),
    callId = getString(R.string.tool_trace_call_id),
    connection = getString(R.string.tool_trace_connection),
    tool = getString(R.string.tool_trace_tool),
    modelTool = getString(R.string.tool_trace_model_tool),
    timing = getString(R.string.tool_trace_timing),
    error = getString(R.string.tool_trace_error),
    arguments = getString(R.string.tool_trace_arguments),
    result = getString(R.string.tool_trace_result),
    exportHeader = { count -> getString(R.string.tool_trace_export_header, count) },
    startedAt = getString(R.string.tool_trace_timing_started_at)
)

@Preview
@Composable
fun ChatInputBox(
    inputState: TextFieldState = rememberTextFieldState(),
    chatEnabled: Boolean = true,
    sendButtonEnabled: Boolean = true,
    isRunning: Boolean = false,
    thinkingEffortState: ThinkingEffortControlState? = null,
    onThinkingEffortSelected: (String?) -> Unit = {},
    selectedAttachments: List<ChatAttachmentDraft> = emptyList(),
    mediaNotice: String? = null,
    visionNotice: String? = null,
    onCopyFailed: () -> Unit = {},
    onFileSelected: (String) -> Unit = {},
    onFileRemoved: (String) -> Unit = {},
    onCancelButtonClick: () -> Unit = {},
    modelSummary: String? = null,
    modelMenu: (@Composable () -> Unit)? = null,
    onSelectModels: () -> Unit = {},
    modelSelectionEnabled: Boolean = false,
    onOpenImageStudio: (() -> Unit)? = null,
    pluginControl: (@Composable () -> Unit)? = null,
    onPersistDraft: () -> Unit = {},
    onSendButtonClick: () -> Unit = {}
) {
    val localStyle = LocalTextStyle.current
    val mergedStyle = localStyle.merge(TextStyle(color = LocalContentColor.current))
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draftFlush = remember(inputState) { DraftFlushHandle() }
    val persistDraft by rememberUpdatedState(onPersistDraft)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        draftFlush.flush(inputState)
        persistDraft()
    }
    DisposableEffect(inputState) {
        onDispose {
            draftFlush.flush(inputState)
            persistDraft()
        }
    }
    var hasQuestionText by remember { mutableStateOf(false) }
    var copyingMedia by remember { mutableStateOf(false) }
    var attachmentMenuOpen by remember { mutableStateOf(false) }
    var pendingDocuments by remember { mutableStateOf<List<ImportedChatDocument>>(emptyList()) }
    var importingDocuments by remember { mutableStateOf(false) }
    var editorGeneration by remember { mutableStateOf(0) }
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            importingDocuments = true
            scope.launch {
                try {
                    require(uris.size <= MAX_DOCUMENTS_PER_IMPORT) { "Choose up to three documents." }
                    pendingDocuments = withContext(Dispatchers.IO) {
                        uris.map { uri ->
                            val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                                ?: throw IllegalArgumentException("Document name unavailable.")
                            context.contentResolver.openInputStream(uri)?.use { readChatDocument(name, it) { stream -> readPdfText(context, stream) } }
                                ?: throw IllegalArgumentException("Document could not be opened.")
                        }
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Toast.makeText(context, if (error is IllegalArgumentException) error.message ?: "Import failed." else "Document import failed.", Toast.LENGTH_LONG).show()
                } finally {
                    importingDocuments = false
                }
            }
        }
    }
    var previewDocument by remember { mutableStateOf<ImportedChatDocument?>(null) }
    if (previewDocument != null) {
        val doc = previewDocument!!
        AlertDialog(onDismissRequest = { previewDocument = null }, title = { Text(doc.name) },
            text = { Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                doc.content.chunked(2000).forEach { Text(it) }
            } }, confirmButton = { TextButton(onClick = { previewDocument = null }) { Text("Back") } })
    } else if (pendingDocuments.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingDocuments = emptyList() },
            title = { Text("Import document text") },
            text = { Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                pendingDocuments.forEachIndexed { index, doc ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(doc.name, style = MaterialTheme.typography.titleSmall)
                            Text("${doc.sizeBytes ?: 0} bytes · ${doc.content.length} extracted characters", style = MaterialTheme.typography.labelSmall)
                            Row {
                                TextButton(onClick = { previewDocument = doc }) { Text("Preview") }
                                TextButton(onClick = { pendingDocuments = pendingDocuments.filterIndexed { i, _ -> i != index } }) { Text("Remove") }
                            }
                        }
                    }
                }
                Text("Text will be added to your editable draft, not uploaded automatically. When you send, selected cloud providers and enabled tools may receive the content. Review it first.")
            } },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        draftFlush.flush(inputState)
                        val merged = appendChatDocuments(inputState.text.toString(), pendingDocuments)
                        draftFlush.currentText = null
                        inputState.edit { replace(0, length, merged) }
                        hasQuestionText = merged.isNotBlank()
                        editorGeneration++
                        pendingDocuments = emptyList()
                    } catch (error: IllegalArgumentException) {
                        Toast.makeText(context, error.message ?: "Import failed.", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Add to draft") }
            },
            dismissButton = { TextButton(onClick = { pendingDocuments = emptyList() }) { Text("Cancel") } }
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        copyingMedia = true
        scope.launch {
            try {
                val remaining = (10 - selectedAttachments.size).coerceAtLeast(0)
                if (uris.size > remaining) Toast.makeText(context, "Up to 10 images per message.", Toast.LENGTH_SHORT).show()
                for (uri in uris.take(remaining)) {
                    val filePath = withContext(Dispatchers.IO) { copyFileToAppDirectory(context, uri) }
                    if (filePath != null) onFileSelected(filePath) else onCopyFailed()
                }
            } finally {
                copyingMedia = false
            }
        }
    }

    val composerIdle = chatEnabled && !isRunning && !copyingMedia && !importingDocuments && pendingDocuments.isEmpty()
    fun insertTask(task: ComposerTask) {
        draftFlush.flush(inputState)
        val updated = appendComposerTask(inputState.text.toString(), task)
        if (updated == null) {
            Toast.makeText(context, "Draft is too large for a quick action.", Toast.LENGTH_SHORT).show()
            return
        }
        draftFlush.currentText = null
        inputState.edit { replace(0, length, updated) }
        hasQuestionText = updated.isNotBlank()
        editorGeneration++
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp
    ) {
        Column {
            val modelControl: @Composable (Modifier) -> Unit = { modifier ->
                Box(modifier) {
                    OutlinedButton(
                        enabled = modelSelectionEnabled && !copyingMedia && !importingDocuments && pendingDocuments.isEmpty(),
                        onClick = { draftFlush.flush(inputState); onSelectModels() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(modelSummary.orEmpty().ifBlank { "Select models" }, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose chat models")
                    }
                    modelMenu?.invoke()
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                if (modelSummary != null && pluginControl != null && maxWidth >= 320.dp && LocalDensity.current.fontScale <= 1.3f) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        modelControl(Modifier.weight(1.35f))
                        Box(Modifier.weight(1f)) { pluginControl.invoke() }
                    }
                } else {
                    Column {
                        if (modelSummary != null) modelControl(Modifier.fillMaxWidth())
                        pluginControl?.invoke()
                    }
                }
            }
            if (copyingMedia) Text("Preparing selected images…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            if (selectedAttachments.isNotEmpty()) {
                FileThumbnailRow(selectedAttachments = selectedAttachments, onFileRemoved = onFileRemoved)
                mediaNotice?.let { Text(it, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                visionNotice?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            }
            if (importingDocuments) Text("Reading documents…", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            key(editorGeneration) { BoundedDraftEditor(
                state = inputState,
                enabled = chatEnabled && !importingDocuments,
                textStyle = mergedStyle,
                flushHandle = draftFlush,
                onHasTextChange = { hasQuestionText = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 36.dp),
                placeholder = {
                    Text(
                        modifier = Modifier.alpha(0.75f),
                        text = if (chatEnabled) stringResource(R.string.ask_a_question) else stringResource(R.string.some_platforms_disabled)
                    )
                }
            ) }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(enabled = composerIdle, onClick = { attachmentMenuOpen = true }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.attach_file))
                    }
                    DropdownMenu(expanded = attachmentMenuOpen, onDismissRequest = { attachmentMenuOpen = false }) {
                        DropdownMenuItem(text = { Text(if (visionNotice == null) "Images (${selectedAttachments.size}/10)" else "Images — select a vision model") }, enabled = composerIdle && selectedAttachments.size < 10 && visionNotice == null, onClick = {
                            attachmentMenuOpen = false
                            filePickerLauncher.launch("image/*")
                        })
                        DropdownMenuItem(text = { Text("Import documents (TXT, CSV, JSON, PDF, DOCX, XLSX)") }, enabled = composerIdle, onClick = {
                            attachmentMenuOpen = false
                            documentPicker.launch(arrayOf("text/plain", "text/csv", "application/json", "application/octet-stream", "application/vnd.ms-excel", "application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                        })
                        androidx.compose.material3.HorizontalDivider()
                        ComposerTask.entries.forEach { task ->
                            DropdownMenuItem(text = { Text(task.label) }, enabled = composerIdle, onClick = {
                                attachmentMenuOpen = false
                                insertTask(task)
                            })
                        }
                        if (onOpenImageStudio != null) {
                            DropdownMenuItem(text = { Text("Open Image Studio") }, enabled = composerIdle, onClick = {
                                attachmentMenuOpen = false
                                draftFlush.flush(inputState)
                                onOpenImageStudio.invoke()
                            })
                        }
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    thinkingEffortState?.let { state ->
                        ThinkingEffortControl(state = state, onSelect = onThinkingEffortSelected)
                    }
                }
                val canSend = isRunning || (chatEnabled && sendButtonEnabled && !copyingMedia && !importingDocuments && pendingDocuments.isEmpty() && (hasQuestionText || selectedAttachments.any { it.status == ChatAttachmentDraft.Status.Ready }) && selectedAttachments.all { it.status == ChatAttachmentDraft.Status.Ready } && (selectedAttachments.isEmpty() || visionNotice == null))
                IconButton(
                    modifier = Modifier.size(48.dp).padding(3.dp).clip(CircleShape).then(
                        if (canSend) Modifier.background(AuroraSend) else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ),
                    enabled = canSend,
                    onClick = if (isRunning) onCancelButtonClick else {
                        { draftFlush.flush(inputState); onSendButtonClick() }
                    }
                ) {
                    if (isRunning) {
                        Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.cancel_active_runs), tint = Color.White)
                    } else {
                        Icon(ImageVector.vectorResource(R.drawable.ic_send), contentDescription = stringResource(R.string.send),
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FileThumbnailRow(
    selectedAttachments: List<ChatAttachmentDraft>,
    onFileRemoved: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        selectedAttachments.forEach { attachment ->
            FileThumbnail(
                attachment = attachment,
                onRemove = { onFileRemoved(attachment.sourceFilePath) }
            )
        }
    }
}

@Composable
internal fun FileThumbnail(
    attachment: ChatAttachmentDraft,
    onRemove: () -> Unit
) {
    val file = File(attachment.preparedFilePath ?: attachment.sourceFilePath)
    val isImage = isImageFile(file.extension)

    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (isImage) {
                MediaThumbnail(file.absolutePath, Modifier.fillMaxSize())
            } else {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_file),
                    contentDescription = file.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            MaterialTheme.colorScheme.error,
                            RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.remove),
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }

            if (attachment.status == ChatAttachmentDraft.Status.Preparing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .size(18.dp),
                    strokeWidth = 2.dp
                )
            }
        }

        Text(
            text = file.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .padding(top = 4.dp)
                .width(72.dp)
        )

        attachment.notice?.let { notice ->
            Text(
                text = notice,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(72.dp)
            )
        }

        attachment.errorMessage?.let { errorMessage ->
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(72.dp)
            )
        }
    }
}

internal fun copyFileToAppDirectory(context: Context, uri: android.net.Uri): String? {
    return try {
        val rawFileName = getFileName(context, uri)
        val sanitizedFileName = sanitizeFileName(rawFileName)

        val attachmentsDir = File(context.filesDir, "attachments")
        attachmentsDir.mkdirs()

        var targetFile = File(attachmentsDir, sanitizedFileName)

        // If file exists, append timestamp to avoid overwrites
        if (targetFile.exists()) {
            val nameWithoutExt = sanitizedFileName.substringBeforeLast(".")
            val ext = sanitizedFileName.substringAfterLast(".", "")
            val uniqueName = if (ext.isNotEmpty()) {
                "${nameWithoutExt}_${java.util.UUID.randomUUID()}.$ext"
            } else {
                "${sanitizedFileName}_${java.util.UUID.randomUUID()}"
            }
            targetFile = File(attachmentsDir, uniqueName)
        }

        // Verify canonical path is within attachments directory to prevent path traversal
        val attachmentsDirCanonical = attachmentsDir.canonicalPath
        val targetFileCanonical = targetFile.canonicalPath
        if (!targetFileCanonical.startsWith(attachmentsDirCanonical + File.separator) &&
            targetFileCanonical != attachmentsDirCanonical
        ) {
            return null
        }

        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        try {
            inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    com.geverna.util.copyBoundedMedia(input, output, com.geverna.util.FileUtils.MAX_UPLOAD_SIZE_BYTES)
                }
            }
        } catch (error: Exception) {
            targetFile.delete()
            throw error
        }

        targetFile.absolutePath
    } catch (e: Exception) {
        null
    }
}

private fun getFileName(context: Context, uri: android.net.Uri): String {
    var fileName = "attachment_${System.currentTimeMillis()}"

    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && nameIndex != -1) {
            fileName = cursor.getString(nameIndex) ?: fileName
        }
    }

    return fileName
}

private fun sanitizeFileName(fileName: String): String {
    val maxLength = 200

    // Remove path separators and ".." segments
    val withoutPathTraversal = fileName
        .replace("..", "")
        .replace("/", "")
        .replace("\\", "")

    // Keep only safe characters: alphanumerics, dash, underscore, dot
    val sanitized = withoutPathTraversal
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
        .take(maxLength)
        .trim('.')

    // If sanitized name is empty, generate a fallback
    return sanitized.ifEmpty { "attachment_${System.currentTimeMillis()}" }
}

private fun isImageFile(extension: String?): Boolean {
    val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")
    return extension?.lowercase() in imageExtensions
}

@Composable
fun ScrollToBottomButton(onClick: () -> Unit) {
    SmallFloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    ) {
        Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.scroll_to_bottom_icon))
    }
}
