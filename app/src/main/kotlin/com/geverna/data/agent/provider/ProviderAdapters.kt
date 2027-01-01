package com.geverna.data.agent.provider

import com.geverna.data.agent.AgentProviderSession
import com.geverna.data.agent.AgentToolDefinition
import com.geverna.data.agent.AgentToolExchange
import com.geverna.data.agent.ProviderEvent
import com.geverna.data.agent.ToolResultContent
import com.geverna.data.context.ConversationTurn
import com.geverna.data.context.ModelCapacityResolver
import com.geverna.data.context.OutputTokenBudget
import com.geverna.data.context.PreparedContext
import com.geverna.data.context.anthropicThinkingPolicy
import com.geverna.data.context.resolvedOutputTokenCap
import com.geverna.data.database.entity.PlatformV2
import com.geverna.data.dto.anthropic.common.MessageContent
import com.geverna.data.dto.anthropic.common.MessageRole
import com.geverna.data.dto.anthropic.common.ToolResultContent as AnthropicToolResultContent
import com.geverna.data.dto.anthropic.common.ToolUseContent
import com.geverna.data.dto.anthropic.request.AnthropicTool
import com.geverna.data.dto.anthropic.request.InputMessage
import com.geverna.data.dto.anthropic.request.MessageRequest
import com.geverna.data.dto.anthropic.request.OutputConfig
import com.geverna.data.dto.google.common.Content
import com.geverna.data.dto.google.common.FunctionCall
import com.geverna.data.dto.google.common.FunctionResponse
import com.geverna.data.dto.google.common.Part
import com.geverna.data.dto.google.common.Role as GoogleRole
import com.geverna.data.dto.google.request.FunctionDeclaration
import com.geverna.data.dto.google.request.GenerateContentRequest
import com.geverna.data.dto.google.request.GenerationConfig
import com.geverna.data.dto.google.request.GoogleFunctionCallingConfig
import com.geverna.data.dto.google.request.GoogleTool
import com.geverna.data.dto.google.request.GoogleToolConfig
import com.geverna.data.dto.google.request.SafetySetting
import com.geverna.data.dto.groq.request.GroqChatCompletionRequest
import com.geverna.data.dto.openai.common.Role as OpenAIRole
import com.geverna.data.dto.openai.common.TextContent as OpenAITextContent
import com.geverna.data.dto.openai.request.ChatCompletionRequest
import com.geverna.data.dto.openai.request.ChatFunction
import com.geverna.data.dto.openai.request.ChatFunctionTool
import com.geverna.data.dto.openai.request.ChatMessage
import com.geverna.data.dto.openai.request.ChatToolCall
import com.geverna.data.dto.openai.request.OpaqueResponseInput
import com.geverna.data.dto.openai.request.ResponseFunctionCallInput
import com.geverna.data.dto.openai.request.ResponseFunctionCallOutput
import com.geverna.data.dto.openai.request.ResponseFunctionTool
import com.geverna.data.dto.openai.request.ResponseInputContent
import com.geverna.data.dto.openai.request.ResponseInputItem
import com.geverna.data.dto.openai.request.ResponseInputMessage
import com.geverna.data.dto.openai.request.ResponsesRequest
import com.geverna.data.dto.openai.response.ResponseCompletedEvent
import com.geverna.data.dto.openai.response.ResponseCreatedEvent
import com.geverna.data.dto.openai.response.ResponseFailedEvent
import com.geverna.data.dto.openai.response.ResponseInProgressEvent
import com.geverna.data.model.ClientType
import com.geverna.data.model.GeminiSafetySettings
import com.geverna.data.model.ThinkingEffort
import com.geverna.data.model.googleThinkingConfig
import com.geverna.data.model.openAIChatReasoningFields
import com.geverna.data.model.openAiResponsesReasoning
import com.geverna.data.model.requestThinkingEffort
import com.geverna.data.network.AnthropicAPI
import com.geverna.data.network.GoogleAPI
import com.geverna.data.network.GroqAPI
import com.geverna.data.network.OpenAIAPI
import com.geverna.data.network.ProviderRequestConfig
import com.geverna.data.repository.GroqReasoningParser
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put

class OpenAIResponsesAdapter @Inject constructor(
    private val api: OpenAIAPI,
    private val attachmentEncoder: ProviderAttachmentEncoder
) {
    suspend fun openSession(
        turns: List<ConversationTurn>,
        platform: PlatformV2,
        prepared: PreparedContext? = null,
        onUnconfirmedRemoteCancellation: (suspend (responseId: String) -> Unit)? = null
    ): AgentProviderSession {
        val encodedTail = attachmentEncoder.responsesInput(turns, platform.uid)
        val nativeItems = parseOpenAiNativeItems(prepared?.nativeItemsJson)
        val initialInput: List<ResponseInputItem> = if (nativeItems.isNotEmpty()) nativeItems + encodedTail else encodedTail
        val config = ProviderRequestConfig(
            apiUrl = platform.apiUrl,
            token = platform.token,
            resumableReplies = platform.resumableReplies &&
                ModelCapacityResolver.supportsResumableReplies(platform),
            onUnconfirmedRemoteCancellation = onUnconfirmedRemoteCancellation
        )
        val chainPreviousResponse = ModelCapacityResolver.supportsPreviousResponseChaining(platform)
        var previousResponseId: String? = null
        // A replayed round has to carry the text the model wrote before its tool calls;
        // a chained round gets it from the stored response instead.
        val assistantTextByRound = mutableMapOf<Int, String>()
        return object : AgentProviderSession {
            override fun streamRound(
                tools: List<AgentToolDefinition>,
                exchanges: List<AgentToolExchange>
            ): Flow<ProviderEvent> = flow {
                val reasoning = openAiResponsesReasoning(platform)
                val request = ResponsesRequest(
                    model = platform.model,
                    input = when {
                        exchanges.isEmpty() -> initialInput

                        previousResponseId == null -> initialInput + exchanges.flatMapIndexed { index, exchange ->
                            exchange.toResponseItems(assistantTextByRound[index])
                        }

                        else -> exchanges.last().results.map { result ->
                            ResponseFunctionCallOutput(result.callId, result.modelText())
                        }
                    },
                    stream = true,
                    instructions = (prepared?.instructions ?: platform.systemPrompt)?.takeIf { it.isNotBlank() },
                    maxOutputTokens = resolvedOutputTokenCap(platform, tools.isNotEmpty()),
                    temperature = if (reasoning == null) platform.temperature else null,
                    topP = if (reasoning == null) platform.topP else null,
                    reasoning = reasoning,
                    previousResponseId = previousResponseId,
                    tools = tools.takeIf { it.isNotEmpty() }?.map { definition ->
                        ResponseFunctionTool(definition.name, definition.description, definition.inputSchema)
                    }
                )
                val assembler = OpenAIResponsesEventAssembler()
                var failed = false
                api.streamResponses(request, platform.timeout, config).collect { event ->
                    if (chainPreviousResponse) {
                        when (event) {
                            is ResponseCreatedEvent -> previousResponseId = event.response.id
                            is ResponseInProgressEvent -> previousResponseId = event.response.id
                            is ResponseCompletedEvent -> previousResponseId = event.response.id
                            is ResponseFailedEvent -> previousResponseId = event.response.id
                            else -> Unit
                        }
                    }
                    assembler.accept(event).forEach { mapped ->
                        when (mapped) {
                            ProviderEvent.Completed -> Unit

                            is ProviderEvent.Failed -> {
                                failed = true
                                emit(mapped)
                            }

                            else -> emit(mapped)
                        }
                    }
                }
                val roundText = assembler.replayText()
                if (roundText.isBlank()) {
                    assistantTextByRound.remove(exchanges.size)
                } else {
                    assistantTextByRound[exchanges.size] = roundText
                }
                if (!failed) emit(ProviderEvent.Completed)
            }
        }
    }
}

class OpenAICompatibleAdapter @Inject constructor(
    private val openAIAPI: OpenAIAPI,
    private val groqAPI: GroqAPI,
    private val attachmentEncoder: ProviderAttachmentEncoder
) {
    suspend fun openSession(turns: List<ConversationTurn>, platform: PlatformV2): AgentProviderSession {
        cloudVisionBlockReason(platform, turns.any {
            it.userMessage.attachments.isNotEmpty() || it.assistantMessage?.attachments?.isNotEmpty() == true
        })?.let { throw IllegalArgumentException(it) }
        val initialMessages = attachmentEncoder.openAIChatMessages(turns, platform.systemPrompt)
        if (platform.compatibleType == ClientType.GROQ) {
            val config = ProviderRequestConfig(platform.apiUrl, platform.token)
            return object : AgentProviderSession {
                override fun streamRound(
                    tools: List<AgentToolDefinition>,
                    exchanges: List<AgentToolExchange>
                ): Flow<ProviderEvent> = flow {
                    val messages = initialMessages + exchanges.flatMap { it.toChatMessages() }
                    val requestTools = tools.takeIf { it.isNotEmpty() }?.map { definition ->
                        ChatFunctionTool(definition.name, definition.description, definition.inputSchema)
                    }
                    val request = createGroqChatCompletionRequest(messages, platform).copy(tools = requestTools)
                    val assembler = ChatCompletionsEventAssembler()
                    val reasoningParser = GroqReasoningParser()
                    var failed = false
                    var usage: ProviderEvent.Usage? = null
                    groqAPI.streamChatCompletion(request, platform.timeout, config).collect { chunk ->
                        chunk.error?.let { error ->
                            failed = true
                            emit(ProviderEvent.Failed(error.message))
                        } ?: run {
                            (chunk.xGroq?.usage ?: chunk.usage).toProviderUsage()?.let { usage = it }
                            chunk.choices.orEmpty().forEach { choice ->
                                reasoningParser.append(
                                    contentChunk = choice.delta?.content ?: choice.message?.content,
                                    reasoningChunk = choice.delta?.reasoning ?: choice.message?.reasoning
                                ).forEach { state ->
                                    state.toProviderEvent()?.let { emit(it) }
                                }
                                if (choice.finishReason == "length") {
                                    failed = true
                                    emit(ProviderEvent.Failed(GROQ_OUTPUT_LIMIT_MESSAGE))
                                } else {
                                    assembler.accept(
                                        content = null,
                                        reasoning = null,
                                        toolCalls = choice.delta?.toolCalls ?: choice.message?.toolCalls,
                                        finishReason = choice.finishReason
                                    ).forEach { emit(it) }
                                }
                            }
                        }
                    }
                    reasoningParser.flush().forEach { state ->
                        state.toProviderEvent()?.let { emit(it) }
                    }
                    if (!failed) {
                        usage?.let { emit(it) }
                        emit(ProviderEvent.Completed)
                    }
                }
            }
        }
        return openChatCompletionsSession(openAIAPI, initialMessages, platform)
    }
}

internal fun openChatCompletionsSession(
    api: OpenAIAPI,
    initialMessages: List<ChatMessage>,
    platform: PlatformV2
): AgentProviderSession {
    val config = ProviderRequestConfig(
        apiUrl = platform.apiUrl,
        token = platform.token,
        mistralChatCompletions = platform.compatibleType == ClientType.MISTRAL
    )
    return object : AgentProviderSession {
        override fun streamRound(
            tools: List<AgentToolDefinition>,
            exchanges: List<AgentToolExchange>
        ): Flow<ProviderEvent> = flow {
            val messages = (initialMessages + exchanges.flatMap { it.toChatMessages() }).map { message ->
                if (isCloudflareWorkersAi(platform.apiUrl) && message.content == null) {
                    message.copy(content = listOf(OpenAITextContent("")))
                } else message
            }
            val requestTools = tools.takeIf { it.isNotEmpty() }?.map { definition ->
                ChatFunctionTool(definition.name, definition.description, definition.inputSchema)
            }
            val reasoningFields = openAIChatReasoningFields(platform)
            val deepSeek = com.geverna.data.model.DeepSeekCapabilities.supported(platform.apiUrl, platform.model)
            val deepSeekThinking = com.geverna.data.model.DeepSeekCapabilities.thinkingEnabled(platform.reasoning, requestTools != null || exchanges.isNotEmpty())
            if (deepSeek && platform.reasoning && !deepSeekThinking && exchanges.isEmpty()) {
                emit(ProviderEvent.Notice("DeepSeek tool-enabled requests use non-thinking mode until exact reasoning replay is supported. Disable plugins to use thinking mode.", persistent = true))
            }
            val deepSeekEffort = com.geverna.data.model.requestThinkingEffort(platform)?.let {
                com.geverna.data.model.DeepSeekCapabilities.effort(it)
            }
            val lockSampling = (deepSeek && deepSeekThinking) || (platform.compatibleType == ClientType.OPENAI && reasoningFields.reasoningEffort != null)
            val request = ChatCompletionRequest(
                model = platform.model,
                messages = messages,
                stream = platform.stream,
                temperature = if (lockSampling) null else platform.temperature,
                topP = if (lockSampling) null else platform.topP,
                maxTokens = resolvedOutputTokenCap(platform, tools.isNotEmpty()),
                reasoningEffort = if (deepSeek) deepSeekEffort.takeIf { deepSeekThinking } else reasoningFields.reasoningEffort,
                reasoning = if (deepSeek) null else reasoningFields.reasoning,
                thinking = if (deepSeek) kotlinx.serialization.json.JsonObject(mapOf("type" to kotlinx.serialization.json.JsonPrimitive(if (deepSeekThinking) "enabled" else "disabled"))) else null,
                streamOptions = if (deepSeek && platform.stream) kotlinx.serialization.json.JsonObject(mapOf("include_usage" to kotlinx.serialization.json.JsonPrimitive(true))) else null,
                tools = requestTools,
                toolChoice = if (isCloudflareWorkersAi(platform.apiUrl) && requestTools != null) "auto" else null
            )
            val assembler = ChatCompletionsEventAssembler()
            var failed = false
            var usage: ProviderEvent.Usage? = null
            api.streamChatCompletion(request, platform.timeout, config).collect { chunk ->
                chunk.error?.let { error ->
                    failed = true
                    emit(ProviderEvent.Failed(error.message))
                } ?: run {
                    chunk.usage.toProviderUsage()?.let { usage = it }
                    chunk.choices.orEmpty().forEach { choice ->
                        val delta = choice.message ?: choice.delta
                        assembler.accept(
                            content = delta.content,
                            reasoning = delta.reasoning ?: delta.reasoningContent,
                            toolCalls = delta.toolCalls,
                            finishReason = choice.finishReason
                        ).forEach { emit(it) }
                        val finishReason = choice.finishReason
                        if (finishReason == "length" ||
                            finishReason == "content_filter" ||
                            (deepSeek && finishReason in setOf("insufficient_system_resource", "aborted"))
                        ) {
                            failed = true
                            val providerName = when {
                                deepSeek -> "DeepSeek"
                                isCloudflareWorkersAi(platform.apiUrl) -> "Cloudflare"
                                else -> "Provider"
                            }
                            emit(ProviderEvent.Failed(when (finishReason) {
                                "length" -> "$providerName reached its output token limit. The reply may be incomplete. Adjust the output budget or request a shorter answer."
                                "content_filter" -> "$providerName stopped the response due to its content safety policy."
                                else -> "$providerName interrupted generation ($finishReason)."
                            }))
                        }
                    }
                }
            }
            if (!failed) {
                usage?.let { emit(it) }
                emit(ProviderEvent.Completed)
            }
        }
    }
}

class AnthropicMessagesAdapter @Inject constructor(
    private val api: AnthropicAPI,
    private val attachmentEncoder: ProviderAttachmentEncoder
) {
    suspend fun openSession(
        turns: List<ConversationTurn>,
        platform: PlatformV2,
        prepared: PreparedContext? = null
    ): AgentProviderSession {
        val encodedTurns = attachmentEncoder.anthropicMessages(turns, platform.uid)
        val initialMessages = nativeAnthropicMessages(prepared?.nativeItemsJson) + encodedTurns
        val assistantContentByRound = mutableMapOf<Int, List<MessageContent>>()
        return object : AgentProviderSession {
            override fun streamRound(
                tools: List<AgentToolDefinition>,
                exchanges: List<AgentToolExchange>
            ): Flow<ProviderEvent> = flow {
                val effort = requestThinkingEffort(platform)
                val thinkingPolicy = anthropicThinkingPolicy(
                    model = platform.model,
                    reasoningEnabled = platform.reasoning,
                    hasTools = tools.isNotEmpty(),
                    effort = effort ?: ThinkingEffort.DEFAULT
                )
                val isThinkingActive = thinkingPolicy.config?.type?.let { it != "disabled" } == true
                val request = MessageRequest(
                    model = platform.model,
                    messages = initialMessages + exchanges.flatMapIndexed { index, exchange ->
                        exchange.toAnthropicMessages(assistantContentByRound[index])
                    },
                    maxTokens = resolvedOutputTokenCap(platform, tools.isNotEmpty()) ?: OutputTokenBudget.ANTHROPIC_DEFAULT_OUTPUT_TOKENS,
                    stream = platform.stream,
                    systemPrompt = prepared?.instructions ?: platform.systemPrompt,
                    temperature = if (isThinkingActive) null else platform.temperature,
                    topP = if (isThinkingActive) null else platform.topP,
                    thinking = thinkingPolicy.config,
                    outputConfig = effort?.let { thinkingPolicy.outputEffort?.let { value -> OutputConfig(effort = value) } },
                    tools = tools.takeIf { it.isNotEmpty() }?.map { definition ->
                        AnthropicTool(definition.name, definition.description, definition.inputSchema)
                    }
                )
                val assembler = AnthropicEventAssembler()
                var failed = false
                api.streamChatMessage(
                    request,
                    platform.timeout,
                    ProviderRequestConfig(
                        apiUrl = platform.apiUrl,
                        token = platform.token,
                        anthropicBetaFeatures = thinkingPolicy.betaFeatures
                    )
                ).collect { chunk ->
                    assembler.accept(chunk).forEach { mapped ->
                        when (mapped) {
                            ProviderEvent.Completed -> Unit

                            is ProviderEvent.Failed -> {
                                failed = true
                                emit(mapped)
                            }

                            else -> emit(mapped)
                        }
                    }
                }
                assembler.replayContent().takeIf { it.isNotEmpty() }?.let { assistantContentByRound[exchanges.size] = it }
                if (!failed) emit(ProviderEvent.Completed)
            }
        }
    }
}

internal fun parseOpenAiNativeItems(json: String?): List<ResponseInputItem> {
    val raw = json?.takeIf { it.isNotBlank() } ?: return emptyList()
    val element = kotlinx.serialization.json.Json.parseToJsonElement(raw)
    val array = element as? kotlinx.serialization.json.JsonArray
        ?: throw IllegalStateException("Failed to restore OpenAI compacted context")
    if (array.isEmpty()) {
        throw IllegalStateException("Failed to restore OpenAI compacted context")
    }
    return array.map { item ->
        runCatching {
            com.geverna.data.network.NetworkClient.openAIJson.decodeFromJsonElement(
                ResponseInputItem.serializer(),
                item
            )
        }.getOrElse {
            val obj = item as? JsonObject ?: throw IllegalStateException("Failed to restore OpenAI compacted context")
            OpaqueResponseInput(obj)
        }
    }
}

internal fun nativeAnthropicMessages(json: String?): List<InputMessage> {
    val raw = json?.takeIf { it.isNotBlank() } ?: return emptyList()
    return runCatching {
        com.geverna.data.network.NetworkClient.json.decodeFromString<List<InputMessage>>(raw)
    }.getOrElse {
        throw IllegalStateException("Failed to restore Anthropic compacted context")
    }.also { messages ->
        if (messages.isEmpty()) {
            throw IllegalStateException("Failed to restore Anthropic compacted context")
        }
    }
}

internal fun geminiToolParameters(schema: JsonObject): JsonObject {
    if ("additionalProperties" !in schema && schema.values.none { it is JsonObject || it is JsonArray }) {
        return schema
    }
    return buildJsonObject {
        schema.forEach { (key, value) ->
            if (key == "additionalProperties") return@forEach
            put(key, if (key in SCHEMA_MAP_KEYWORDS) stripAdditionalPropertiesInSchemaMap(value) else stripAdditionalProperties(value))
        }
    }
}

// Keys under these keywords are caller-defined names, so a property literally named
// additionalProperties must survive while the keyword itself is stripped everywhere else.
private val SCHEMA_MAP_KEYWORDS = setOf("properties", "patternProperties", "definitions", "\$defs")

private fun stripAdditionalPropertiesInSchemaMap(value: JsonElement): JsonElement = when (value) {
    is JsonObject -> buildJsonObject {
        value.forEach { (name, member) -> put(name, stripAdditionalProperties(member)) }
    }

    else -> stripAdditionalProperties(value)
}

private fun stripAdditionalProperties(value: JsonElement): JsonElement = when (value) {
    is JsonObject -> geminiToolParameters(value)
    is JsonArray -> JsonArray(value.map(::stripAdditionalProperties))
    else -> value
}

class GeminiAdapter @Inject constructor(
    private val api: GoogleAPI,
    private val attachmentEncoder: ProviderAttachmentEncoder
) {
    suspend fun openSession(turns: List<ConversationTurn>, platform: PlatformV2): AgentProviderSession {
        val initialContents = attachmentEncoder.googleContents(turns, platform.uid)
        val config = ProviderRequestConfig(platform.apiUrl, platform.token)
        val modelPartsByRound = mutableMapOf<Int, List<Part>>()
        return object : AgentProviderSession {
            override fun streamRound(
                tools: List<AgentToolDefinition>,
                exchanges: List<AgentToolExchange>
            ): Flow<ProviderEvent> = flow {
                val request = GenerateContentRequest(
                    contents = initialContents + exchanges.flatMapIndexed { index, exchange ->
                        exchange.toGeminiContents(modelPartsByRound[index])
                    },
                    generationConfig = GenerationConfig(
                        temperature = platform.temperature,
                        topP = platform.topP,
                        maxOutputTokens = resolvedOutputTokenCap(platform, tools.isNotEmpty()),
                        thinkingConfig = googleThinkingConfig(platform)
                    ),
                    systemInstruction = platform.systemPrompt?.takeIf { it.isNotBlank() }?.let { prompt ->
                        Content(parts = listOf(Part.text(prompt)))
                    },
                    safetySettings = platform.googleSafetySettings(),
                    tools = tools.takeIf { it.isNotEmpty() }?.let { definitions ->
                        listOf(
                            GoogleTool(
                                definitions.map { definition ->
                                    FunctionDeclaration(
                                        definition.name,
                                        definition.description,
                                        geminiToolParameters(definition.inputSchema)
                                    )
                                }
                            )
                        )
                    },
                    toolConfig = tools.takeIf { it.isNotEmpty() }?.let {
                        GoogleToolConfig(GoogleFunctionCallingConfig(mode = "AUTO"))
                    }
                )
                var failed = false
                var usage: ProviderEvent.Usage? = null
                api.streamGenerateContent(request, platform.model, platform.timeout, config).collect { response ->
                    val parts = response.candidates.orEmpty().flatMap { it.content?.parts.orEmpty() }
                    if (parts.isNotEmpty()) {
                        modelPartsByRound[exchanges.size] = modelPartsByRound[exchanges.size].orEmpty() + parts
                    }
                    val safetyError = when {
                        response.promptFeedback?.blockReason != null ->
                            "Gemini safety settings blocked the prompt: ${response.promptFeedback.blockReason}"

                        response.candidates.orEmpty().any { it.finishReason == "SAFETY" } ->
                            "Gemini safety settings blocked the response."

                        else -> null
                    }
                    if (safetyError != null) {
                        failed = true
                        emit(ProviderEvent.Failed(safetyError))
                    } else {
                        GeminiEventMapper.accept(response).forEach { mapped ->
                            if (mapped is ProviderEvent.Failed) failed = true
                            emit(mapped)
                        }
                        if (!failed) {
                            GeminiEventMapper.usage(response)?.let { usage = it }
                        }
                    }
                }
                if (!failed) {
                    usage?.let { emit(it) }
                    emit(ProviderEvent.Completed)
                }
            }
        }
    }
}

private fun AgentToolExchange.toChatMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        role = OpenAIRole.ASSISTANT,
        toolCalls = calls.map { call ->
            ChatToolCall(call.callId, ChatFunction(call.name, call.arguments.toString()))
        }
    )
) + results.map { result ->
    ChatMessage(
        role = OpenAIRole.TOOL,
        content = listOf(OpenAITextContent(result.modelText())),
        toolCallId = result.callId
    )
}

private fun com.geverna.data.dto.ApiState.toProviderEvent(): ProviderEvent? = when (this) {
    is com.geverna.data.dto.ApiState.Success -> ProviderEvent.TextDelta(textChunk)
    is com.geverna.data.dto.ApiState.Thinking -> ProviderEvent.ThinkingDelta(thinkingChunk)
    is com.geverna.data.dto.ApiState.Notice -> null
    is com.geverna.data.dto.ApiState.Compaction -> null
    is com.geverna.data.dto.ApiState.Loading -> null
    is com.geverna.data.dto.ApiState.Done -> null
    is com.geverna.data.dto.ApiState.ToolCall -> null
    is com.geverna.data.dto.ApiState.Error -> ProviderEvent.Failed(message)
}

private fun AgentToolExchange.toAnthropicMessages(assistantContent: List<MessageContent>?): List<InputMessage> = listOf(
    InputMessage(
        MessageRole.ASSISTANT,
        assistantContent ?: calls.map { call -> ToolUseContent(call.callId, call.name, call.arguments) }
    ),
    InputMessage(
        MessageRole.USER,
        results.map { result ->
            AnthropicToolResultContent(result.callId, result.modelText(), result.isError)
        }
    )
)

// Replayed calls carry no item id. OpenAI rejects a function_call that names its fc_ id unless the
// reasoning item it came with is replayed too, and that item cannot be rebuilt from the stream.
private fun AgentToolExchange.toResponseItems(assistantText: String?): List<ResponseInputItem> = listOfNotNull(
    assistantText?.let { text -> ResponseInputMessage(role = "assistant", content = ResponseInputContent.text(text)) }
) + calls.map { call ->
    ResponseFunctionCallInput(
        callId = call.callId,
        name = call.name,
        arguments = call.arguments.toString()
    )
} + results.map { result ->
    ResponseFunctionCallOutput(result.callId, result.modelText())
}

private fun AgentToolExchange.toGeminiContents(modelParts: List<Part>?): List<Content> {
    val callsById = calls.associateBy { it.callId }
    val originalCalls = modelParts.orEmpty().mapNotNull { it.functionCall }
    return listOf(
        Content(
            GoogleRole.MODEL,
            modelParts ?: calls.map { call -> Part(functionCall = FunctionCall(call.callId, call.name, call.arguments)) }
        ),
        Content(
            GoogleRole.USER,
            results.mapNotNull { result ->
                val call = callsById[result.callId] ?: return@mapNotNull null
                val providerCallId = if (modelParts == null) result.callId else originalCalls.getOrNull(calls.indexOf(call))?.id
                Part(
                    functionResponse = FunctionResponse(
                        id = providerCallId,
                        name = call.name,
                        response = result.modelJson()
                    )
                )
            }
        )
    )
}

private fun com.geverna.data.agent.AgentToolResult.modelText(): String = when (val value = content) {
    is ToolResultContent.Text -> value.text
    is ToolResultContent.Json -> value.value.toString()
    is ToolResultContent.ResourceLinks -> value.links.joinToString("\n") { link -> link.uri }
}

private fun com.geverna.data.agent.AgentToolResult.modelJson(): JsonObject = when (val value = content) {
    is ToolResultContent.Json -> value.value.asResponseObject()

    is ToolResultContent.Text -> buildJsonObject {
        put("result", value.text)
        if (isError) put("isError", true)
    }

    is ToolResultContent.ResourceLinks -> buildJsonObject {
        put("resources", JsonArray(value.links.map { link -> JsonPrimitive(link.uri) }))
        if (isError) put("isError", true)
    }
}

private fun JsonElement.asResponseObject(): JsonObject = this as? JsonObject ?: buildJsonObject { put("result", this@asResponseObject) }

private fun PlatformV2.googleSafetySettings(): List<SafetySetting> = listOf(
    SafetySetting(
        GeminiSafetySettings.HARM_CATEGORY_HARASSMENT,
        GeminiSafetySettings.normalizeThreshold(harassmentSafetyThreshold)
    ),
    SafetySetting(
        GeminiSafetySettings.HARM_CATEGORY_HATE_SPEECH,
        GeminiSafetySettings.normalizeThreshold(hateSpeechSafetyThreshold)
    ),
    SafetySetting(
        GeminiSafetySettings.HARM_CATEGORY_SEXUALLY_EXPLICIT,
        GeminiSafetySettings.normalizeThreshold(sexuallyExplicitSafetyThreshold)
    ),
    SafetySetting(
        GeminiSafetySettings.HARM_CATEGORY_DANGEROUS_CONTENT,
        GeminiSafetySettings.normalizeThreshold(dangerousContentSafetyThreshold)
    )
)

private fun createGroqChatCompletionRequest(
    messages: List<ChatMessage>,
    platform: PlatformV2
): GroqChatCompletionRequest {
    val isGptOssModel = platform.model.contains("gpt-oss", ignoreCase = true)
    val reasoningEffort = requestThinkingEffort(platform)?.storageValue
    return GroqChatCompletionRequest(
        model = platform.model,
        messages = messages,
        stream = platform.stream,
        temperature = platform.temperature,
        topP = platform.topP,
        maxCompletionTokens = resolvedOutputTokenCap(platform),
        reasoningEffort = reasoningEffort,
        reasoningFormat = when {
            reasoningEffort != null -> null
            platform.reasoning && !isGptOssModel -> "parsed"
            !platform.reasoning && !isGptOssModel -> "hidden"
            else -> null
        },
        includeReasoning = when {
            platform.reasoning && isGptOssModel -> true
            !platform.reasoning && isGptOssModel -> false
            else -> null
        }
    )
}

private const val GROQ_OUTPUT_LIMIT_MESSAGE =
    "Groq reached the model output limit before producing a final answer."

internal fun isCloudflareWorkersAi(url: String): Boolean = runCatching {
    val uri = java.net.URI(url)
    uri.scheme.equals("https", ignoreCase = true) &&
        (uri.host.equals("api.cloudflare.com", ignoreCase = true) ||
            uri.host.equals("gateway.ai.cloudflare.com", ignoreCase = true))
}.getOrDefault(false)
