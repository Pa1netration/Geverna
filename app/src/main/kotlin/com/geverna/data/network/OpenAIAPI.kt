package com.geverna.data.network

import com.geverna.data.dto.openai.request.ChatCompletionRequest
import com.geverna.data.dto.openai.request.CompactResponsesRequest
import com.geverna.data.dto.openai.request.CompactResponsesResult
import com.geverna.data.dto.openai.request.ResponsesRequest
import com.geverna.data.dto.openai.response.ChatCompletionChunk
import com.geverna.data.dto.openai.response.ResponsesStreamEvent
import kotlinx.coroutines.flow.Flow

interface OpenAIAPI {
    fun streamChatCompletion(
        request: ChatCompletionRequest,
        timeoutSeconds: Int,
        config: ProviderRequestConfig
    ): Flow<ChatCompletionChunk>

    fun streamResponses(
        request: ResponsesRequest,
        timeoutSeconds: Int,
        config: ProviderRequestConfig
    ): Flow<ResponsesStreamEvent>

    suspend fun uploadFile(
        filePath: String,
        fileName: String,
        mimeType: String,
        config: ProviderRequestConfig
    ): UploadedProviderFile

    suspend fun isFileAvailable(fileId: String, config: ProviderRequestConfig): Boolean

    suspend fun compactResponses(
        request: CompactResponsesRequest,
        timeoutSeconds: Int,
        config: ProviderRequestConfig
    ): CompactResponsesResult
}
