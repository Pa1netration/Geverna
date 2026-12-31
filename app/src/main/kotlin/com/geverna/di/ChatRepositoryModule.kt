package com.geverna.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.geverna.data.agent.tool.AgentToolResolver
import com.geverna.data.context.ContextBuilder
import com.geverna.data.context.HttpRemoteContextWindowLookup
import com.geverna.data.context.ModelCapacityCache
import com.geverna.data.context.RoomCompactionStore
import com.geverna.data.database.dao.AgentPersistenceDao
import com.geverna.data.database.dao.AgentRunDao
import com.geverna.data.database.dao.ChatPlatformModelV2Dao
import com.geverna.data.database.dao.ChatRoomDao
import com.geverna.data.database.dao.ChatRoomV2Dao
import com.geverna.data.database.dao.CompactionDao
import com.geverna.data.database.dao.MessageDao
import com.geverna.data.database.dao.MessageV2Dao
import com.geverna.data.localmodel.LocalModelReplacementCoordinator
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.network.AnthropicAPI
import com.geverna.data.network.GoogleAPI
import com.geverna.data.network.GroqAPI
import com.geverna.data.network.NetworkClient
import com.geverna.data.network.OpenAIAPI
import com.geverna.data.repository.ChatRepository
import com.geverna.data.repository.ChatRepositoryImpl
import com.geverna.data.repository.LocalModelRepository
import com.geverna.data.repository.ModelCatalogRepository
import com.geverna.data.repository.SettingRepository
import com.geverna.data.repository.ToolEventRecorder
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ChatRepositoryModule {

    @Provides
    @Singleton
    fun provideChatRepository(
        @ApplicationContext context: Context,
        chatRoomDao: ChatRoomDao,
        messageDao: MessageDao,
        chatRoomV2Dao: ChatRoomV2Dao,
        messageV2Dao: MessageV2Dao,
        chatPlatformModelV2Dao: ChatPlatformModelV2Dao,
        agentPersistenceDao: AgentPersistenceDao,
        agentRunDao: AgentRunDao,
        settingRepository: SettingRepository,
        openAIAPI: OpenAIAPI,
        groqAPI: GroqAPI,
        anthropicAPI: AnthropicAPI,
        googleAPI: GoogleAPI,
        attachmentUploadCoordinator: com.geverna.data.repository.AttachmentUploadCoordinator,
        contextBuilder: ContextBuilder,
        agentToolResolver: AgentToolResolver,
        toolEventRecorder: ToolEventRecorder,
        localRuntime: LocalRuntime,
        localModelRepository: LocalModelRepository,
        modelCatalogRepository: ModelCatalogRepository,
        @DeviceSocModel
        deviceSocModel: String,
        compactionDao: CompactionDao,
        networkClient: NetworkClient,
        localModelReplacementCoordinator: LocalModelReplacementCoordinator,
        modelCapacityCache: ModelCapacityCache,
        sharedMemory: com.geverna.data.memory.SharedMemoryStore
    ): ChatRepository = ChatRepositoryImpl(
        context,
        chatRoomDao,
        messageDao,
        chatRoomV2Dao,
        messageV2Dao,
        chatPlatformModelV2Dao,
        agentPersistenceDao,
        agentRunDao,
        settingRepository,
        openAIAPI,
        groqAPI,
        anthropicAPI,
        googleAPI,
        attachmentUploadCoordinator,
        contextBuilder,
        agentToolResolver,
        toolEventRecorder,
        localRuntime,
        localModelRepository,
        modelCatalogRepository,
        deviceSocModel,
        RoomCompactionStore(compactionDao),
        HttpRemoteContextWindowLookup(networkClient),
        localModelReplacementCoordinator,
        modelCapacityCache,
        sharedMemory
    )
}
