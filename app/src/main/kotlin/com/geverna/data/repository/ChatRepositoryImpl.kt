package com.geverna.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.geverna.R
import com.geverna.data.ModelConstants
import com.geverna.data.agent.AgentProviderSession
import com.geverna.data.agent.AgentRunEvent
import com.geverna.data.agent.AgentRunLimits
import com.geverna.data.agent.AgentRunner
import com.geverna.data.agent.AgentToolDefinition
import com.geverna.data.agent.AgentToolExchange
import com.geverna.data.agent.AgentToolResult
import com.geverna.data.agent.ProviderEvent
import com.geverna.data.agent.ToolResultContent
import com.geverna.data.agent.provider.AnthropicMessagesAdapter
import com.geverna.data.agent.provider.GeminiAdapter
import com.geverna.data.agent.provider.LiteRtLmAdapter
import com.geverna.data.agent.provider.MistralAdapter
import com.geverna.data.agent.provider.OpenAICompatibleAdapter
import com.geverna.data.agent.provider.OpenAIResponsesAdapter
import com.geverna.data.agent.provider.ProviderAttachmentEncoder
import com.geverna.data.agent.provider.withChatVisualInstructions
import com.geverna.data.agent.provider.cloudVisionBlockReason
import com.geverna.data.agent.provider.isCloudflareWorkersAi
import com.geverna.data.agent.tool.PluginRoutingPolicy
import com.geverna.data.agent.tool.AgentToolResolver
import com.geverna.data.agent.tool.ResolvedAgentTool
import com.geverna.data.context.AnthropicNativeCompactor
import com.geverna.data.context.ApiErrorKind
import com.geverna.data.context.CompactionCoordinator
import com.geverna.data.context.CompactionOutcome
import com.geverna.data.context.CompactionResult
import com.geverna.data.context.CompactionStatus
import com.geverna.data.context.CompactionStore
import com.geverna.data.context.ContextBuilder
import com.geverna.data.context.ConversationTurn
import com.geverna.data.context.ModelCapacityCache
import com.geverna.data.context.ModelCapacityResolver
import com.geverna.data.context.ModelContextSettings
import com.geverna.data.context.OpenAINativeCompactor
import com.geverna.data.context.PreparedContext
import com.geverna.data.context.ProviderContextPolicy
import com.geverna.data.context.RemoteContextWindowLookup
import com.geverna.data.context.TextContextCompactor
import com.geverna.data.context.TokenEstimator
import com.geverna.data.context.UnifiedTokenBudget
import com.geverna.data.context.ToolEvidence
import com.geverna.data.context.attributedTurnsForCompaction
import com.geverna.data.context.groupPersistedConversation
import com.geverna.data.context.outputReserveTokens
import com.geverna.data.context.isGroqGptOss
import com.geverna.data.database.dao.AgentPersistenceDao
import com.geverna.data.database.dao.AgentRunDao
import com.geverna.data.database.dao.ChatPlatformModelV2Dao
import com.geverna.data.database.dao.ChatRoomDao
import com.geverna.data.database.dao.ChatRoomV2Dao
import com.geverna.data.database.dao.MessageDao
import com.geverna.data.database.dao.MessageV2Dao
import com.geverna.data.database.entity.ChatPlatformModelV2
import com.geverna.data.database.entity.ChatRoom
import com.geverna.data.database.entity.ChatRoomV2
import com.geverna.data.database.entity.Message
import com.geverna.data.database.entity.MessageV2
import com.geverna.data.database.entity.PersistAgentRetryRequest
import com.geverna.data.database.entity.PersistAgentRetryResult
import com.geverna.data.database.entity.PersistAgentTurnRequest
import com.geverna.data.database.entity.PersistAgentTurnResult
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.database.entity.ToolEvent
import com.geverna.data.database.entity.AssistantTimelineItemType
import com.geverna.data.database.entity.effectiveTimeline
import com.geverna.data.database.entity.effectiveContent
import com.geverna.data.database.entity.effectiveRunId
import com.geverna.data.dto.ApiState
import com.geverna.data.localmodel.LocalModelReplacementCoordinator
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.model.ApiType
import com.geverna.data.model.ClientType
import com.geverna.data.model.requestThinkingEffort
import com.geverna.data.model.thinkingEffortParameterRejected
import com.geverna.data.network.AnthropicAPI
import com.geverna.data.network.GoogleAPI
import com.geverna.data.network.GroqAPI
import com.geverna.data.network.OpenAIAPI
import com.geverna.di.DeviceSocModel
import com.geverna.util.FileUtils
import com.geverna.util.stripAssistantErrorNote
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.geverna.data.usage.observeUsageRound
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString

class ChatRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val chatRoomDao: ChatRoomDao,
    private val messageDao: MessageDao,
    private val chatRoomV2Dao: ChatRoomV2Dao,
    private val messageV2Dao: MessageV2Dao,
    private val chatPlatformModelV2Dao: ChatPlatformModelV2Dao,
    private val agentPersistenceDao: AgentPersistenceDao,
    private val agentRunDao: AgentRunDao,
    private val settingRepository: SettingRepository,
    private val openAIAPI: OpenAIAPI,
    private val groqAPI: GroqAPI,
    private val anthropicAPI: AnthropicAPI,
    private val googleAPI: GoogleAPI,
    private val attachmentUploadCoordinator: AttachmentUploadCoordinator,
    private val contextBuilder: ContextBuilder,
    private val agentToolResolver: AgentToolResolver,
    private val toolEventRecorder: ToolEventRecorder,
    private val localRuntime: LocalRuntime,
    private val localModelRepository: LocalModelRepository,
    private val modelCatalogRepository: ModelCatalogRepository,
    @param:DeviceSocModel private val deviceSocModel: String,
    private val compactionStore: CompactionStore,
    private val remoteContextWindowLookup: RemoteContextWindowLookup,
    private val localModelReplacementCoordinator: LocalModelReplacementCoordinator = LocalModelReplacementCoordinator(),
    modelCapacityCache: ModelCapacityCache = ModelCapacityCache(),
    private val sharedMemory: com.geverna.data.memory.SharedMemoryStore? = null
) : ChatRepository {
    private val providerAttachmentEncoder = ProviderAttachmentEncoder(context)
    private val openAIResponsesAdapter = OpenAIResponsesAdapter(openAIAPI, providerAttachmentEncoder)
    private val openAICompatibleAdapter = OpenAICompatibleAdapter(openAIAPI, groqAPI, providerAttachmentEncoder)
    private val mistralAdapter = MistralAdapter(openAIAPI, providerAttachmentEncoder)
    private val anthropicMessagesAdapter = AnthropicMessagesAdapter(anthropicAPI, providerAttachmentEncoder)
    private val geminiAdapter = GeminiAdapter(googleAPI, providerAttachmentEncoder)
    private val liteRtLmAdapter = LiteRtLmAdapter(
        localRuntime = localRuntime,
        localModelRepository = localModelRepository,
        ignoredAttachmentsNotice = contextString(
            R.string.local_platform_ignored_attachments,
            LiteRtLmAdapter.DEFAULT_IGNORED_ATTACHMENTS
        ),
        modelNotDownloadedError = contextString(
            R.string.local_platform_model_not_downloaded,
            LiteRtLmAdapter.DEFAULT_MODEL_NOT_DOWNLOADED
        ),
        waitingForEngineNotice = contextString(
            R.string.local_platform_waiting_for_engine,
            LiteRtLmAdapter.DEFAULT_WAITING_FOR_ENGINE
        ),
        tooManyImagesNotice = contextString(
            R.string.local_platform_too_many_images,
            LiteRtLmAdapter.DEFAULT_TOO_MANY_IMAGES
        ),
        loadingModelNotice = contextString(
            R.string.local_platform_loading_model,
            LiteRtLmAdapter.DEFAULT_LOADING_MODEL
        ),
        gpuUnavailableNotice = contextString(
            R.string.local_platform_gpu_unavailable_cpu,
            LiteRtLmAdapter.DEFAULT_GPU_UNAVAILABLE
        ),
        npuUnavailableNotice = contextString(
            R.string.local_platform_npu_unavailable_cpu,
            LiteRtLmAdapter.DEFAULT_NPU_UNAVAILABLE
        ),
        engineLoadFailedError = contextString(
            R.string.local_platform_engine_load_failed,
            LiteRtLmAdapter.DEFAULT_ENGINE_LOAD_FAILED
        ),
        modelCatalogRepository = modelCatalogRepository,
        deviceSocModel = deviceSocModel,
        npuUnavailableGpuNotice = contextString(
            R.string.local_platform_npu_unavailable_gpu,
            LiteRtLmAdapter.DEFAULT_NPU_UNAVAILABLE_GPU
        ),
        requestModelReplacement = localModelReplacementCoordinator::request,
        incompatibleLegacyModelError = contextString(
            R.string.local_platform_incompatible_legacy_model,
            LiteRtLmAdapter.DEFAULT_INCOMPATIBLE_LEGACY_MODEL
        ),
        modelReplacementRequiredError = contextString(
            R.string.local_platform_model_replacement_required,
            LiteRtLmAdapter.DEFAULT_MODEL_REPLACEMENT_REQUIRED
        ),
        loadImageBytes = { attachment ->
            val filePath = attachment.preparedFilePath.ifBlank { attachment.localFilePath }
            FileUtils.readImageBytesForLocalInference(context, filePath)
        }
    )
    private val capacityResolver = ModelCapacityResolver(
        compactionStore,
        modelCatalogRepository,
        deviceSocModel,
        remoteContextWindowLookup,
        localAccelerator = liteRtLmAdapter::resolvedAccelerator,
        hostedCache = modelCapacityCache
    )
    private val compactionCoordinator = CompactionCoordinator(
        store = compactionStore,
        contextBuilder = contextBuilder,
        capacityResolver = capacityResolver,
        textCompactor = TextContextCompactor(::generateSamePlatformText),
        nativeCompactors = listOf(
            OpenAINativeCompactor(openAIAPI) { input -> encodeOpenAiCompactInput(input) },
            AnthropicNativeCompactor(anthropicAPI) { input -> encodeAnthropicCompactInput(input) }
        )
    )

    override suspend fun completeChat(
        userMessages: List<MessageV2>,
        assistantMessages: List<List<MessageV2>>,
        platform: PlatformV2,
        runId: String, pluginSelection: String?
    ): Flow<ApiState> = flow {
        emit(ApiState.Loading)
        try {
            val visualPlatform = platform.withChatVisualInstructions()
            val query = userMessages.lastOrNull()?.content.orEmpty()
            val resolvedTools = agentToolResolver.resolve(visualPlatform.uid, pluginSelection, query)
            val platform = visualPlatform.withSharedMemory(query, estimateAssignedToolDefinitionTokens(resolvedTools), resolvedTools.isNotEmpty())
            val allowedToolKeys = resolvedTools.map { it.connectionUid to it.modelToolName }.toSet()
            val standaloneGreeting = pluginSelection.isNullOrEmpty() && PluginRoutingPolicy.isGreeting(query)
            val oldRunIds = if (standaloneGreeting) emptyList() else assistantMessages.flatten()
                .filter { it.platformType == platform.uid }.mapNotNull { it.effectiveRunId() }.distinct()
            val oldEvents = oldRunIds.chunked(500).flatMap { agentPersistenceDao.getToolEvents(it) }
            val tracedRuns = oldEvents.map { it.runId }.toSet()
            val blockedRuns = oldEvents.filter { (it.connectionUidSnapshot to it.modelToolName) !in allowedToolKeys }
                .map { it.runId }.toSet()
            val keptIndices = userMessages.indices.filter { index ->
                index == userMessages.lastIndex || (!standaloneGreeting && assistantMessages.getOrNull(index).orEmpty().none {
                    it.platformType == platform.uid && (it.effectiveRunId() in blockedRuns ||
                        (it.effectiveRunId() !in tracedRuns && it.effectiveTimeline().any { item -> item.type == AssistantTimelineItemType.TOOL }))
                })
            }
            val requestUsers = keptIndices.map { userMessages[it] }
            val requestAssistants = keptIndices.map { index ->
                if (index == userMessages.lastIndex) emptyList() else assistantMessages.getOrNull(index).orEmpty()
            }
            // Never restore a checkpoint built from excluded tool-backed turns or a greeting's old history.
            val chatId = if (standaloneGreeting || keptIndices.size != userMessages.size || blockedRuns.isNotEmpty()) 0
                else userMessages.firstOrNull()?.chatId ?: 0
            // Past raw tool outcomes are never automatically re-injected as user instructions.
            val toolEvidence = emptyList<ToolEvidence>()
            val toolDefinitionTokens = estimateAssignedToolDefinitionTokens(resolvedTools)
            val outputReserve = outputReserveTokens(platform, resolvedTools.isNotEmpty())
            val outcome = compactionCoordinator.prepare(
                chatId = chatId,
                userMessages = requestUsers,
                assistantMessages = requestAssistants,
                platform = platform,
                toolEvidence = toolEvidence,
                toolDefinitionTokens = toolDefinitionTokens,
                toolDefinitionNames = resolvedTools.map { it.tool.definition.name },
                outputReserve = outputReserve,
                onCompactionState = { active -> emit(ApiState.Compaction(active)) }
            )
            val prepared = when (outcome) {
                is CompactionOutcome.NeedsCapacity -> {
                    emit(
                        ApiState.Error(
                            message = contextWindowRequiredMessage(),
                            kind = ApiErrorKind.MODEL_CAPACITY_UNKNOWN,
                            platformUid = platform.uid,
                            model = platform.model,
                            endpoint = platform.apiUrl
                        )
                    )
                    return@flow
                }

                is CompactionOutcome.Failed -> {
                    emit(ApiState.Error(outcome.message, ApiErrorKind.COMPACTION_FAILED, platform.uid, platform.model, platform.apiUrl))
                    return@flow
                }

                is CompactionOutcome.InputTooLarge -> {
                    emit(ApiState.Error(outcome.message, ApiErrorKind.INPUT_TOO_LARGE, platform.uid, platform.model, platform.apiUrl))
                    return@flow
                }

                is CompactionOutcome.Compacted -> outcome.prepared

                is CompactionOutcome.Ready -> outcome.prepared
            }
            if (prepared.omittedHistoryTurns > 0) {
                emit(ApiState.Notice(
                    "Context: ${prepared.turns.size} turns selected, ${prepared.omittedHistoryTurns} omitted; " +
                        "estimated input ${prepared.tokenBudget.estimatedInputTokens} tokens. Full chat history kept.",
                    false
                ))
            }
            val requestBudget = prepared.tokenBudget
            if (UnifiedTokenBudget.nearLimit(requestBudget.contextLimit, requestBudget.estimatedInputTokens, requestBudget.outputReserve)) {
                emit(ApiState.Notice(
                    "Estimated context: ${requestBudget.estimatedInputTokens} input + ${requestBudget.outputReserve} output reserve / ${requestBudget.contextLimit} tokens. " +
                        "Instructions: ${requestBudget.instructionTokens}; tool definitions: ${requestBudget.toolDefinitionTokens}. " +
                        "Estimates may differ from provider usage.", false
                ))
            }
            val onUnconfirmedCancellation: suspend (String) -> Unit = {
                agentRunDao.recordCancellationWarning(
                    runId,
                    contextString(R.string.chat_remote_cancellation_unconfirmed, "Remote cancellation could not be confirmed. The provider may still be generating this reply.")
                )
            }
            val session = openPreparedSession(
                prepared.turns,
                platform,
                resolvedTools.map { it.tool },
                prepared,
                onUnconfirmedCancellation
            )
            val runnerTools = if (session.handlesToolsInternally) {
                emptyList()
            } else {
                resolvedTools.map { it.tool }
            }
            val trace = ToolTraceSession(runId, resolvedTools, toolEventRecorder)

            var activePrepared = prepared
            val mutableSession = object : AgentProviderSession {
                var inner = session
                override val handlesToolsInternally: Boolean
                    get() = inner.handlesToolsInternally
                override fun streamRound(
                    tools: List<AgentToolDefinition>,
                    exchanges: List<AgentToolExchange>
                ) = inner.streamRound(tools, exchanges).observeUsageRound(
                    context = context,
                    provider = when {
                        com.geverna.data.model.DeepSeekCapabilities.officialEndpoint(platform.apiUrl) -> "DeepSeek"
                        isCloudflareWorkersAi(platform.apiUrl) -> "Cloudflare"
                        else -> platform.compatibleType.name
                    },
                    model = platform.model,
                    contextLimit = activePrepared.tokenBudget.contextLimit
                )
            }
            val completedExchanges = mutableListOf<AgentToolExchange>()
            val assistantProgress = StringBuilder()
            var usageAdjustment = 0
            var latestUsage: ProviderEvent.Usage? = null
            var lastRequestEstimate = prepared.tokenBudget.estimatedInputTokens
            var didCompactDuringRun = false
            var compactedProgressLength = 0
            var runCompleted = false
            var producedProviderOutput = false
            var retryWithoutEffort = false
            var requestPlatform = platform
            val runner = AgentRunner(
                limits = if (isGroqGptOss(platform)) AgentRunLimits(maxToolOutputBytes = 8 * 1024) else AgentRunLimits(),
                afterCompleteExchange = { exchanges ->
                    // The callback follows exactly one completed exchange. Keep the durable source
                    // separately when the provider's working exchange list is replaced.
                    completedExchanges += exchanges.last()
                    val pendingEvidence = exchanges.toToolEvidence(runId)
                    val exchangeTokens = exchanges.fold(TokenEstimator.estimateEvidence(pendingEvidence)) { total, exchange ->
                        exchange.calls.fold(total) { subtotal, call ->
                            UnifiedTokenBudget.sum(subtotal, TokenEstimator.estimateText(call.arguments.toString()), 16)
                        }
                    }
                    val nextEstimate = UnifiedTokenBudget.sum(activePrepared.tokenBudget.estimatedInputTokens, exchangeTokens,
                        TokenEstimator.estimateText(assistantProgress.substring(compactedProgressLength)))
                    val reserve = outputReserveTokens(requestPlatform, resolvedTools.isNotEmpty())
                    val needsCompaction = UnifiedTokenBudget.atLimit(activePrepared.tokenBudget.contextLimit,
                        nextEstimate, usageAdjustment.coerceAtLeast(0), reserve)
                    if (!needsCompaction) {
                        lastRequestEstimate = nextEstimate
                        exchanges
                    } else {
                        val progressMessages = requestAssistants.toMutableList()
                        while (progressMessages.size < requestUsers.size) progressMessages += emptyList<MessageV2>()
                        if (progressMessages.isNotEmpty()) {
                            progressMessages[progressMessages.lastIndex] = listOf(
                                MessageV2(
                                    content = assistantProgress.toString().ifBlank {
                                        "Completed tool actions are included below; continue the current request."
                                    },
                                    platformType = platform.uid,
                                    currentRunId = runId
                                )
                            )
                        }
                        // Mid-run state is transient until the transcript is committed. Never save
                        // a checkpoint covering actions that are not yet durable.
                        when (
                            val mid = compactionCoordinator.prepare(
                                chatId = 0,
                                userMessages = requestUsers,
                                assistantMessages = progressMessages,
                                platform = requestPlatform,
                                toolEvidence = toolEvidence + completedExchanges.toToolEvidence(runId),
                                toolDefinitionTokens = toolDefinitionTokens,
                                toolDefinitionNames = resolvedTools.map { it.tool.definition.name },
                                force = true,
                                protectCurrent = false,
                                outputReserve = outputReserve,
                                onCompactionState = { active -> emit(ApiState.Compaction(active)) }
                            )
                        ) {
                            is CompactionOutcome.Compacted -> {
                                activePrepared = mid.prepared
                                mutableSession.inner = openPreparedSession(
                                    activePrepared.turns,
                                    requestPlatform,
                                    resolvedTools.map { it.tool },
                                    activePrepared,
                                    onUnconfirmedCancellation
                                )
                                didCompactDuringRun = true
                                usageAdjustment = 0
                                latestUsage = null
                                lastRequestEstimate = activePrepared.tokenBudget.estimatedInputTokens
                                compactedProgressLength = assistantProgress.length
                                completedExchanges.toList()
                            }

                            is CompactionOutcome.Failed -> throw ContextPreparationException(mid.message, ApiErrorKind.COMPACTION_FAILED)

                            is CompactionOutcome.InputTooLarge -> throw ContextPreparationException(mid.message, ApiErrorKind.INPUT_TOO_LARGE)

                            is CompactionOutcome.NeedsCapacity -> throw ContextPreparationException(contextWindowRequiredMessage(), ApiErrorKind.MODEL_CAPACITY_UNKNOWN)

                            is CompactionOutcome.Ready -> throw ContextPreparationException("Context could not be reduced. Original transcript was kept.", ApiErrorKind.COMPACTION_FAILED)
                        }
                    }
                }
            )
            runner.run(mutableSession, runnerTools).collect { runEvent ->
                when (runEvent) {
                    is AgentRunEvent.Provider -> when (val providerEvent = runEvent.event) {
                        is ProviderEvent.ThinkingDelta -> {
                            producedProviderOutput = true
                            emit(ApiState.Thinking(providerEvent.text))
                        }

                        is ProviderEvent.TextDelta -> {
                            producedProviderOutput = true
                            assistantProgress.append(providerEvent.text)
                            emit(ApiState.Success(providerEvent.text))
                        }

                        is ProviderEvent.Usage -> {
                            latestUsage = providerEvent
                            usageAdjustment = UnifiedTokenBudget.usageAdjustment(providerEvent.inputTokens, lastRequestEstimate, providerEvent.outputTokens)
                        }

                        is ProviderEvent.Failed -> {
                            val canRetry = !producedProviderOutput &&
                                completedExchanges.isEmpty() &&
                                !retryWithoutEffort &&
                                requestThinkingEffort(platform) != null &&
                                thinkingEffortParameterRejected(providerEvent.message)
                            if (canRetry) {
                                retryWithoutEffort = true
                            } else {
                                emit(ApiState.Error(providerEvent.message))
                            }
                        }

                        is ProviderEvent.Notice -> emit(ApiState.Notice(providerEvent.message, providerEvent.persistent))

                        is ProviderEvent.ToolCall -> {
                            producedProviderOutput = true
                            val toolEvent = trace.start(providerEvent)
                            emit(ApiState.ToolCall(toolEvent.sequence))
                        }

                        is ProviderEvent.ToolResult -> Unit

                        ProviderEvent.Completed -> runCompleted = true
                    }

                    is AgentRunEvent.ToolStarted -> Unit

                    is AgentRunEvent.ToolFinished -> trace.finish(runEvent.call, runEvent.result)

                    is AgentRunEvent.Notice -> emit(ApiState.Notice(runEvent.message, runEvent.persistent))
                }
            }
            if (retryWithoutEffort) {
                rememberEffortUnsupported(platform)
                emit(
                    ApiState.Notice(
                        contextString(
                            R.string.thinking_effort_rejected_notice,
                            "This model rejected the thinking effort setting. Retrying without it."
                        ),
                        persistent = true
                    )
                )
                requestPlatform = platform.copy().also { retryPlatform -> retryPlatform.omitThinkingEffort = true }
                mutableSession.inner = openPreparedSession(
                    prepared.turns,
                    requestPlatform,
                    resolvedTools.map { it.tool },
                    prepared,
                    onUnconfirmedCancellation
                )
                runner.run(mutableSession, runnerTools).collect { runEvent ->
                    when (runEvent) {
                        is AgentRunEvent.Provider -> when (val providerEvent = runEvent.event) {
                            is ProviderEvent.ThinkingDelta -> emit(ApiState.Thinking(providerEvent.text))

                            is ProviderEvent.TextDelta -> {
                                assistantProgress.append(providerEvent.text)
                                emit(ApiState.Success(providerEvent.text))
                            }

                            is ProviderEvent.Usage -> latestUsage = providerEvent

                            is ProviderEvent.Failed -> emit(ApiState.Error(providerEvent.message))

                            is ProviderEvent.Notice -> emit(ApiState.Notice(providerEvent.message, providerEvent.persistent))

                            is ProviderEvent.ToolCall -> {
                                val toolEvent = trace.start(providerEvent)
                                emit(ApiState.ToolCall(toolEvent.sequence))
                            }

                            is ProviderEvent.ToolResult -> Unit

                            ProviderEvent.Completed -> runCompleted = true
                        }

                        is AgentRunEvent.ToolStarted -> Unit

                        is AgentRunEvent.ToolFinished -> trace.finish(runEvent.call, runEvent.result)

                        is AgentRunEvent.Notice -> emit(ApiState.Notice(runEvent.message, runEvent.persistent))
                    }
                }
            }
            val usage = latestUsage
            if (runCompleted && !didCompactDuringRun && usage != null && userMessages.isNotEmpty()) {
                val completedMessages = requestAssistants.toMutableList()
                while (completedMessages.size < requestUsers.size) completedMessages += emptyList<MessageV2>()
                completedMessages[completedMessages.lastIndex] = listOf(
                    MessageV2(content = assistantProgress.toString(), platformType = platform.uid, currentRunId = runId)
                )
                compactionCoordinator.recordUsage(
                    chatId,
                    platform,
                    contextBuilder.build(requestUsers, completedMessages, platform),
                    emptyList(),
                    resolvedTools.map { it.tool.definition.name },
                    prepared,
                    usage.inputTokens + usage.outputTokens
                )
            }
        } finally {
            withContext(NonCancellable) {
                toolEventRecorder.cancelRun(runId, currentEpochSeconds())
            }
        }
    }.catch { error ->
        emit(ApiState.Error(error.message ?: "Failed to complete chat", (error as? ContextPreparationException)?.kind ?: ApiErrorKind.GENERIC, platform.uid, platform.model, platform.apiUrl))
    }.onCompletion {
        emit(ApiState.Done)
    }

    private suspend fun ensureProviderReferencesForTurns(
        turns: List<ConversationTurn>,
        platform: PlatformV2
    ): List<ConversationTurn> {
        val preparedUserMessages = prepareMessagesForPlatform(turns.map { it.userMessage }, platform)
        return turns.mapIndexed { index, turn ->
            turn.copy(userMessage = preparedUserMessages[index])
        }
    }

    private suspend fun validateInlineBudgetIfNeeded(
        contextTurns: List<ConversationTurn>,
        platform: PlatformV2
    ) {
        if (platform.compatibleType == ClientType.MISTRAL) {
            attachmentUploadCoordinator.validateMistralVisionLimits(contextTurns)
        }
        val maxInlineBytes = ProviderContextPolicy.forPlatform(platform).maxInlineAttachmentBytes ?: return
        attachmentUploadCoordinator.validateInlineAttachmentBudget(contextTurns, maxInlineBytes)
    }

    private suspend fun prepareMessagesForPlatform(
        messages: List<MessageV2>,
        platform: PlatformV2
    ): List<MessageV2> {
        val updatedMessages = messages.map { attachmentUploadCoordinator.ensureMessageAttachmentsForPlatform(it, platform) }
        val changedMessages = updatedMessages
            .zip(messages)
            .mapNotNull { (updated, original) -> updated.takeIf { it.id != 0 && it != original } }

        if (changedMessages.isNotEmpty()) {
            messageV2Dao.editMessages(*changedMessages.toTypedArray())
        }

        return updatedMessages
    }

    override suspend fun fetchChatList(): List<ChatRoom> = chatRoomDao.getChatRooms()

    override suspend fun fetchChatListV2(): List<ChatRoomV2> = chatRoomV2Dao.getChatRooms()

    override suspend fun searchChatsV2(query: String): List<ChatRoomV2> {
        if (query.isBlank()) {
            return chatRoomV2Dao.getChatRooms()
        }

        // Search by title
        val titleMatches = chatRoomV2Dao.searchChatRoomsByTitle(query)

        // Search by message content and get chat IDs
        val messageMatchChatIds = messageV2Dao.searchMessagesByContent(query)

        // Get all chat rooms and filter by message match IDs
        val allChatRooms = chatRoomV2Dao.getChatRooms()
        val messageMatches = allChatRooms.filter { it.id in messageMatchChatIds }

        // Combine results and remove duplicates, maintaining order by updatedAt
        return (titleMatches + messageMatches)
            .distinctBy { it.id }
            .sortedByDescending { it.updatedAt }
    }

    override suspend fun fetchMessages(chatId: Int): List<Message> = messageDao.loadMessages(chatId)

    override suspend fun fetchMessagesV2(chatId: Int): List<MessageV2> = messageV2Dao.loadMessages(chatId)

    override fun observeMessagesV2(chatId: Int): Flow<List<MessageV2>> = messageV2Dao.observeMessages(chatId)

    override fun observeAgentRuns(chatId: Int) = agentRunDao.observeByChatId(chatId)

    override fun observeToolEvents(chatId: Int): Flow<List<ToolEvent>> = toolEventRecorder.observeChat(chatId)

    override suspend fun fetchChatPlatformModels(chatId: Int): Map<String, String> = chatPlatformModelV2Dao.getByChatId(chatId).associate {
        it.platformUid to it.model
    }

    override suspend fun saveChatPlatformModels(chatId: Int, models: Map<String, String>) {
        val rows = models
            .filterKeys { it.isNotBlank() }
            .map { (platformUid, model) ->
                ChatPlatformModelV2(
                    chatId = chatId,
                    platformUid = platformUid,
                    model = model.trim()
                )
            }

        if (rows.isNotEmpty()) {
            chatPlatformModelV2Dao.upsertAll(*rows.toTypedArray())
        }
    }

    override suspend fun persistAgentTurn(request: PersistAgentTurnRequest): PersistAgentTurnResult = agentPersistenceDao.persistAgentTurn(request)

    override suspend fun persistAgentRetry(request: PersistAgentRetryRequest): PersistAgentRetryResult = agentPersistenceDao.persistAgentRetry(request)

    override suspend fun markAgentRunRunning(runId: String, startedAt: Long): Boolean = agentRunDao.markRunning(runId, startedAt) == 1

    override suspend fun finishAgentRun(
        runId: String,
        status: String,
        completedAt: Long,
        terminalError: String?
    ): Boolean = agentRunDao.finishRunning(runId, status, completedAt, terminalError) == 1

    override suspend fun finishQueuedAgentRun(
        runId: String,
        status: String,
        completedAt: Long,
        terminalError: String?
    ): Boolean = agentRunDao.finishQueued(runId, status, completedAt, terminalError) == 1

    override suspend fun finishActiveAgentRun(
        runId: String,
        status: String,
        completedAt: Long,
        terminalError: String?
    ): Boolean = agentRunDao.finishActive(runId, status, completedAt, terminalError) == 1

    override suspend fun updateAgentMessage(message: MessageV2) {
        messageV2Dao.editMessages(message)
    }

    override suspend fun interruptActiveAgentRuns(completedAt: Long): Int = agentRunDao.interruptActiveRuns(completedAt)

    override suspend fun migrateToChatRoomV2MessageV2() {
        val leftOverChatRoomV2s = chatRoomV2Dao.getChatRooms()
        leftOverChatRoomV2s.forEach { chatPlatformModelV2Dao.deleteByChatId(it.id) }
        chatRoomV2Dao.deleteChatRooms(*leftOverChatRoomV2s.toTypedArray())

        val chatList = fetchChatList()
        val platforms = settingRepository.fetchPlatformV2s()
        val apiTypeMap = mutableMapOf<ApiType, String>()
        val modelByPlatformUid = mutableMapOf<String, String>()

        platforms.forEach { platform ->
            modelByPlatformUid[platform.uid] = platform.model
            when (platform.name) {
                "OpenAI" -> apiTypeMap[ApiType.OPENAI] = platform.uid
                "Anthropic" -> apiTypeMap[ApiType.ANTHROPIC] = platform.uid
                "Google" -> apiTypeMap[ApiType.GOOGLE] = platform.uid
                "Groq" -> apiTypeMap[ApiType.GROQ] = platform.uid
                "Ollama" -> apiTypeMap[ApiType.OLLAMA] = platform.uid
            }
        }

        chatList.forEach { chatRoom ->
            val messages = messageDao.loadMessages(chatRoom.id).map { m ->
                MessageV2(
                    id = m.id,
                    chatId = m.chatId,
                    content = m.content,
                    attachments = listOf(),
                    revisions = listOf(),
                    linkedMessageId = m.linkedMessageId,
                    platformType = m.platformType?.let { apiTypeMap[it] },
                    createdAt = m.createdAt
                )
            }

            val enabledPlatformUids = chatRoom.enabledPlatform.mapNotNull { apiTypeMap[it] }.filter { it.isNotBlank() }
            chatRoomV2Dao.addChatRoom(
                ChatRoomV2(
                    id = chatRoom.id,
                    title = chatRoom.title,
                    enabledPlatform = enabledPlatformUids,
                    createdAt = chatRoom.createdAt,
                    updatedAt = chatRoom.createdAt
                )
            )

            val modelRows = enabledPlatformUids.map { platformUid ->
                ChatPlatformModelV2(
                    chatId = chatRoom.id,
                    platformUid = platformUid,
                    model = modelByPlatformUid[platformUid] ?: ""
                )
            }

            if (modelRows.isNotEmpty()) {
                chatPlatformModelV2Dao.upsertAll(*modelRows.toTypedArray())
            }

            messageV2Dao.addMessages(*messages.toTypedArray())
        }
    }

    override fun generateDefaultChatTitle(messages: List<MessageV2>): String? = messages.sortedBy { it.createdAt }.firstOrNull { it.platformType == null }?.content?.replace('\n', ' ')?.take(50)

    override suspend fun updateChatTitle(chatRoom: ChatRoomV2, title: String) {
        chatRoomV2Dao.editChatRoom(chatRoom.copy(title = title.replace('\n', ' ').take(50)))
    }

    override suspend fun updateChatThinkingEffort(chatId: Int, thinkingEffort: String?) {
        if (chatId <= 0) return
        chatRoomV2Dao.updateThinkingEffort(chatId, thinkingEffort)
    }

    override suspend fun saveChat(chatRoom: ChatRoomV2, messages: List<MessageV2>, chatPlatformModels: Map<String, String>): ChatRoomV2 {
        if (chatRoom.id == 0) {
            // New Chat
            val chatId = chatRoomV2Dao.addChatRoom(chatRoom)
            val updatedMessages = messages.map { it.copy(chatId = chatId.toInt()) }
            messageV2Dao.addMessages(*updatedMessages.toTypedArray())
            saveChatPlatformModels(
                chatId = chatId.toInt(),
                models = chatPlatformModels.filterKeys { it in chatRoom.enabledPlatform }
            )

            val savedChatRoom = chatRoom.copy(id = chatId.toInt())
            updateChatTitle(savedChatRoom, updatedMessages[0].content)

            return savedChatRoom.copy(title = updatedMessages[0].content.replace('\n', ' ').take(50))
        }

        agentPersistenceDao.saveChatSnapshot(
            chatRoom = chatRoom,
            messages = messages,
            chatPlatformModels = chatPlatformModels.filterKeys { it in chatRoom.enabledPlatform }
        )

        return chatRoom
    }

    override suspend fun duplicateChatV2(chatRoom: ChatRoomV2): ChatRoomV2 {
        val duplicatedTitle = "${chatRoom.title} (copy)".take(50)
        val timestamp = System.currentTimeMillis() / 1000
        val duplicate = agentPersistenceDao.duplicateChatWithHistory(
            sourceChatId = chatRoom.id,
            title = duplicatedTitle,
            timestamp = timestamp
        )
        return duplicate
    }

    override suspend fun branchChatV2(chatRoom: ChatRoomV2, throughUserMessageId: Int): ChatRoomV2 =
        agentPersistenceDao.duplicateChatWithHistory(
            sourceChatId = chatRoom.id,
            title = chatRoom.title.take(41) + " (branch)",
            timestamp = System.currentTimeMillis() / 1000,
            throughUserMessageId = throughUserMessageId
        )

    override suspend fun deleteChats(chatRooms: List<ChatRoom>) {
        chatRoomDao.deleteChatRooms(*chatRooms.toTypedArray())
    }

    override suspend fun deleteChatsV2(chatRooms: List<ChatRoomV2>) {
        chatRoomV2Dao.deleteChatRooms(*chatRooms.toTypedArray())
        val composerStore = ComposerStateStore(context)
        chatRooms.forEach { composerStore.clearConversation(ComposerStateStore.draftKey(it.id, emptyList())) }
    }

    override suspend fun getModelContextSettings(platform: PlatformV2): ModelContextSettings {
        val detected = capacityResolver.detectedWindow(platform)
        val overrideTokens = compactionStore.getCapacity(platform.uid, platform.apiUrl, platform.model)?.overrideContextWindowTokens
        return ModelContextSettings(
            platformUid = platform.uid,
            model = platform.model,
            endpoint = platform.apiUrl,
            overrideContextWindowTokens = overrideTokens,
            detectedContextWindowTokens = detected,
            resumableReplies = platform.resumableReplies,
            supportsResumableReplies = ModelCapacityResolver.supportsResumableReplies(platform),
            canCompact = true
        )
    }

    override suspend fun saveModelContextSettings(
        platform: PlatformV2,
        contextWindowTokens: Int?,
        resumableReplies: Boolean
    ) {
        capacityResolver.saveOverride(platform, contextWindowTokens)
        val current = settingRepository.getPlatformV2ById(platform.id) ?: platform
        if (current.resumableReplies != resumableReplies) {
            settingRepository.updatePlatformV2(current.copy(resumableReplies = resumableReplies))
        }
    }

    override suspend fun compactNow(chatId: Int, platform: PlatformV2): CompactionResult {
        val grouped = groupPersistedConversation(messageV2Dao.loadMessages(chatId))
        val resolvedTools = emptyList<ResolvedAgentTool>()
        val outcome = compactionCoordinator.prepare(
            chatId = chatId,
            userMessages = grouped.first,
            assistantMessages = grouped.second,
            platform = platform,
            toolEvidence = emptyList(),
            toolDefinitionTokens = estimateAssignedToolDefinitionTokens(resolvedTools),
            toolDefinitionNames = resolvedTools.map { it.tool.definition.name },
            force = true,
            outputReserve = outputReserveTokens(platform, resolvedTools.isNotEmpty())
        )
        return outcome.toResult()
    }

    override suspend fun validateDraftCapacity(platform: PlatformV2, message: MessageV2, pluginSelection: String?): CompactionResult? {
        // MCP servers are listed over the network. A slow one only makes this estimate leave out
        // its tool definitions; the reply lists the tools again before it calls the provider.
        val resolvedTools = try {
            withTimeoutOrNull(DRAFT_TOOL_DISCOVERY_TIMEOUT_MS) { agentToolResolver.resolve(platform.uid, pluginSelection, message.content) }
        } catch (error: CancellationException) {
            // A draft check for another profile on the same MCP connection timed out and cancelled
            // the shared connect. Only a cancellation of this send stops the check.
            currentCoroutineContext().ensureActive()
            null
        }
        val toolDefinitionTokens = resolvedTools?.let(::estimateAssignedToolDefinitionTokens) ?: 0
        val hasTools = resolvedTools?.isNotEmpty() ?: true
        val presentationPlatform = platform.withChatVisualInstructions().withSharedMemory(message.content, toolDefinitionTokens, hasTools, draft = true)
        return compactionCoordinator.validateDraft(presentationPlatform, message, toolDefinitionTokens, outputReserveTokens(presentationPlatform, hasTools))?.toResult()
    }

    private suspend fun PlatformV2.withSharedMemory(query: String, toolTokens: Int, hasTools: Boolean, draft: Boolean = false): PlatformV2 {
        val store = sharedMemory ?: return this
        val onDevice = compatibleType == ClientType.LITERT_LM
        val capacity = if (draft) capacityResolver.resolveForDraft(this) else capacityResolver.resolve(this)
        val window = (capacity as? com.geverna.data.context.ModelCapacityResolution.Known)?.capacity?.effectiveContextWindowTokens
        val retrieval = com.geverna.data.memory.MemoryRetrieval
        val budget = retrieval.budget(window, retrieval.estimate(systemPrompt.orEmpty()), retrieval.estimate(query), outputReserveTokens(this, hasTools), toolTokens, onDevice)
        val prompt = store.prompt(systemPrompt, onDevice, query, budget, recordStats = !draft)
        return if (prompt == systemPrompt) this else copy(systemPrompt = prompt, resumableReplies = false)
    }

    private suspend fun generateSamePlatformText(platform: PlatformV2, systemPrompt: String, turns: List<ConversationTurn>): String {
        val session = openPreparedSession(turns, platform.copy(systemPrompt = systemPrompt, resumableReplies = false), emptyList())
        val text = StringBuilder()
        session.streamRound(emptyList(), emptyList()).collect { event ->
            when (event) {
                is ProviderEvent.TextDelta -> text.append(event.text)
                is ProviderEvent.Failed -> throw IllegalStateException(event.message)
                else -> Unit
            }
        }
        return text.toString()
    }

    private fun estimateAssignedToolDefinitionTokens(resolvedTools: List<ResolvedAgentTool>): Int = resolvedTools.fold(0) { total, tool ->
        val definition = tool.tool.definition
        UnifiedTokenBudget.sum(total, TokenEstimator.estimateToolDefinition(
            name = definition.name,
            description = definition.description,
            schemaJson = definition.inputSchema.toString()
        ))
    }

    private fun compactTurnsWithEvidence(input: com.geverna.data.context.CompactInput): List<ConversationTurn> = attributedTurnsForCompaction(input.turns, input.toolEvidence)

    private suspend fun encodeOpenAiCompactInput(input: com.geverna.data.context.CompactInput): kotlinx.serialization.json.JsonArray {
        val messages = providerAttachmentEncoder.responsesInput(ensureProviderReferencesForTurns(compactTurnsWithEvidence(input), input.platform), input.platform.uid)
        return kotlinx.serialization.json.JsonArray(
            messages.map { message ->
                kotlinx.serialization.json.Json.parseToJsonElement(
                    com.geverna.data.network.NetworkClient.openAIJson.encodeToString(message)
                )
            }
        )
    }

    private suspend fun encodeAnthropicCompactInput(input: com.geverna.data.context.CompactInput) = providerAttachmentEncoder.anthropicMessages(ensureProviderReferencesForTurns(compactTurnsWithEvidence(input), input.platform), input.platform.uid)

    private suspend fun openPreparedSession(
        turns: List<ConversationTurn>,
        platform: PlatformV2,
        tools: List<com.geverna.data.agent.AgentTool>,
        prepared: PreparedContext? = null,
        onUnconfirmedRemoteCancellation: (suspend (String) -> Unit)? = null
    ): AgentProviderSession {
        cloudVisionBlockReason(platform, turns.any {
            it.userMessage.attachments.isNotEmpty() || it.assistantMessage?.attachments?.isNotEmpty() == true
        })?.let { throw IllegalArgumentException(it) }
        val preparedTurns = ensureProviderReferencesForTurns(turns, platform)
        validateInlineBudgetIfNeeded(preparedTurns, platform)
        return when (platform.compatibleType) {
            ClientType.OPENAI -> if (com.geverna.data.model.DeepSeekCapabilities.officialEndpoint(platform.apiUrl) || isCloudflareWorkersAi(platform.apiUrl) || preparedTurns.useCompatibleVision(platform)) {
                openAICompatibleAdapter.openSession(preparedTurns, platform)
            } else {
                openAIResponsesAdapter.openSession(preparedTurns, platform, prepared, onUnconfirmedRemoteCancellation)
            }

            ClientType.GROQ, ClientType.OLLAMA, ClientType.OPENROUTER, ClientType.CUSTOM ->
                openAICompatibleAdapter.openSession(preparedTurns, platform)

            ClientType.MISTRAL -> mistralAdapter.openSession(preparedTurns, platform)

            ClientType.ANTHROPIC -> anthropicMessagesAdapter.openSession(preparedTurns, platform, prepared)

            ClientType.GOOGLE -> geminiAdapter.openSession(preparedTurns, platform)

            ClientType.LITERT_LM -> liteRtLmAdapter.openSession(preparedTurns, platform, tools)
        }
    }

    private fun List<AgentToolExchange>.toToolEvidence(runId: String): List<ToolEvidence> = flatMap { exchange ->
        exchange.results.map { result ->
            val call = exchange.calls.firstOrNull { it.callId == result.callId }
            ToolEvidence(
                runId = runId,
                toolName = call?.name ?: result.callId,
                result = "Arguments: ${call?.arguments}\nOutcome: " + when (val content = result.content) {
                    is ToolResultContent.Text -> content.text
                    is ToolResultContent.Json -> content.value.toString()
                    is ToolResultContent.ResourceLinks -> content.links.joinToString { link -> "${link.name.orEmpty()}: ${link.uri}" }
                },
                isError = result.isError
            )
        }
    }

    private fun CompactionOutcome.toResult(): CompactionResult = when (this) {
        is CompactionOutcome.Ready -> CompactionResult(CompactionStatus.UNCHANGED, "Context already within budget.", prepared)
        is CompactionOutcome.Compacted -> CompactionResult(CompactionStatus.SUCCESS, "Conversation compacted.", prepared, checkpoint)
        is CompactionOutcome.NeedsCapacity -> CompactionResult(CompactionStatus.NEEDS_CAPACITY, contextWindowRequiredMessage())
        is CompactionOutcome.Failed -> CompactionResult(CompactionStatus.FAILED, message, checkpoint = preservedCheckpoint)
        is CompactionOutcome.InputTooLarge -> CompactionResult(CompactionStatus.INPUT_TOO_LARGE, message)
    }
    private fun contextString(resId: Int, fallback: String): String = runCatching { context.getString(resId) }.getOrDefault(fallback)

    private fun contextWindowRequiredMessage(): String = contextString(R.string.chat_context_window_required, "Enter this model’s context window before continuing.")

    private suspend fun rememberEffortUnsupported(platform: com.geverna.data.database.entity.PlatformV2) {
        val current = runCatching { settingRepository.fetchPlatformV2s() }
            .getOrNull()
            ?.firstOrNull { saved -> saved.uid == platform.uid }
            ?: return
        if (platform.model in current.effortUnsupportedModels) return
        settingRepository.updatePlatformV2(
            current.copy(effortUnsupportedModels = (current.effortUnsupportedModels + platform.model).distinct())
        )
    }
}

private const val DRAFT_TOOL_DISCOVERY_TIMEOUT_MS = 5_000L

private fun List<ConversationTurn>.useCompatibleVision(platform: PlatformV2): Boolean {
    if (ModelConstants.isOfficialOpenAiApiUrl(platform.apiUrl)) return false
    return any { turn ->
        turn.userMessage.attachments.isNotEmpty() || turn.assistantMessage?.attachments?.isNotEmpty() == true
    }
}

internal fun MessageV2.sendableAssistantContent(): String {
    val strippedContent = com.geverna.data.network.stripChatOutputImages(stripAssistantErrorNote(effectiveContent())).trim()
    return if (strippedContent.startsWith("Error: ")) "" else strippedContent
}

internal fun MessageV2.hasSendableAssistantPayload(): Boolean = sendableAssistantContent().isNotBlank() || attachments.isNotEmpty()

internal fun validateResponseInputPartsOrThrow(messageContent: String, partCount: Int, messageId: Int) {
    if (messageContent.isBlank() && partCount == 0) {
        throw IllegalStateException("No encodable message content for messageId=$messageId")
    }
}

private class ContextPreparationException(message: String, val kind: ApiErrorKind) : IllegalStateException(message)

private class ToolTraceSession(
    private val runId: String,
    tools: List<ResolvedAgentTool>,
    private val recorder: ToolEventRecorder
) {
    private val toolsByName = tools.associateBy { it.modelToolName }
    private val pendingEventIds = mutableMapOf<String, ArrayDeque<String>>()
    private var sequence = 0

    suspend fun start(call: ProviderEvent.ToolCall): ToolEvent {
        val resolved = toolsByName[call.name]
        val event = recorder.startTool(
            runId = runId,
            sequence = sequence++,
            callId = call.callId,
            toolName = resolved?.realToolName ?: call.name,
            modelToolName = call.name,
            arguments = call.arguments,
            connectionUid = resolved?.connectionUid,
            connectionName = resolved?.connectionName,
            startedAt = currentEpochSeconds()
        )
        pendingEventIds.getOrPut(call.callId, ::ArrayDeque).addLast(event.eventId)
        return event
    }

    suspend fun finish(call: ProviderEvent.ToolCall, result: AgentToolResult) {
        val eventId = pendingEventIds[call.callId]?.removeFirstOrNull() ?: return
        recorder.finishTool(
            eventId = eventId,
            result = result,
            completedAt = currentEpochSeconds(),
            error = result.errorMessage()
        )
    }
}

private fun AgentToolResult.errorMessage(): String? {
    if (!isError) return null
    return when (val value = content) {
        is ToolResultContent.Text -> value.text
        is ToolResultContent.Json -> value.value.toString()
        is ToolResultContent.ResourceLinks -> "Tool call failed."
    }
}

private fun currentEpochSeconds(): Long = System.currentTimeMillis() / 1000
