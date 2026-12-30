package com.geverna.di

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.geverna.data.network.ChatOutputImageStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.geverna.data.network.AnthropicAPI
import com.geverna.data.network.AnthropicAPIImpl
import com.geverna.data.network.GoogleAPI
import com.geverna.data.network.GoogleAPIImpl
import com.geverna.data.network.GroqAPI
import com.geverna.data.network.GroqAPIImpl
import com.geverna.data.network.NetworkClient
import com.geverna.data.network.OpenAIAPI
import com.geverna.data.network.OpenAIAPIImpl
import io.ktor.client.engine.cio.CIO
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideNetworkClient(): NetworkClient = NetworkClient(CIO)

    @Provides
    @Singleton
    fun provideOpenAIAPI(networkClient: NetworkClient, @ApplicationContext context: Context): OpenAIAPI =
        OpenAIAPIImpl(networkClient, ChatOutputImageStore(context.cacheDir.resolve("chat-output-images")))

    @Provides
    @Singleton
    fun provideGroqAPI(networkClient: NetworkClient): GroqAPI = GroqAPIImpl(networkClient)

    @Provides
    @Singleton
    fun provideAnthropicAPI(networkClient: NetworkClient): AnthropicAPI = AnthropicAPIImpl(networkClient)

    @Provides
    @Singleton
    fun provideGoogleAPI(networkClient: NetworkClient): GoogleAPI = GoogleAPIImpl(networkClient)
}
