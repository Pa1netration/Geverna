package com.geverna.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.geverna.BuildConfig
import com.geverna.data.database.dao.LocalModelDao
import com.geverna.data.huggingface.HuggingFaceOAuthConfig
import com.geverna.data.huggingface.HuggingFaceTokenStore
import com.geverna.data.localmodel.GatedDownloadCoordinator
import com.geverna.data.localmodel.LocalModelDownloadProber
import com.geverna.data.localmodel.LocalModelDownloadProberImpl
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.repository.LocalModelRepository
import com.geverna.data.repository.LocalModelRepositoryImpl
import com.geverna.presentation.ui.localmodel.HuggingFaceAuthClient
import com.geverna.presentation.ui.localmodel.HuggingFaceAuthClientImpl
import com.geverna.presentation.ui.localmodel.LocalDownloadGuards
import com.geverna.presentation.ui.localmodel.LocalDownloadGuardsImpl
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
object LocalModelModule {

    @Provides
    @Singleton
    fun provideLocalModelDownloadProber(
        impl: LocalModelDownloadProberImpl
    ): LocalModelDownloadProber = impl

    @Provides
    @Singleton
    fun provideGatedDownloadCoordinator(
        tokenStore: HuggingFaceTokenStore,
        prober: LocalModelDownloadProber
    ): GatedDownloadCoordinator = GatedDownloadCoordinator(
        tokenStore = tokenStore,
        prober = prober,
        isOAuthConfigured = {
            HuggingFaceOAuthConfig.isConfigured(
                BuildConfig.HF_OAUTH_CLIENT_ID,
                BuildConfig.HF_OAUTH_REDIRECT_URI
            )
        },
        ioDispatcher = Dispatchers.IO
    )

    @Provides
    @Singleton
    fun provideLocalDownloadGuards(
        impl: LocalDownloadGuardsImpl
    ): LocalDownloadGuards = impl

    @Provides
    fun provideHuggingFaceAuthClient(
        impl: HuggingFaceAuthClientImpl
    ): HuggingFaceAuthClient = impl

    @Provides
    @Singleton
    fun provideLocalModelRepository(
        @ApplicationContext context: Context,
        localModelDao: LocalModelDao,
        @DeviceSocModel
        deviceSocModel: String,
        localRuntime: LocalRuntime
    ): LocalModelRepository = LocalModelRepositoryImpl(
        context = context,
        localModelDao = localModelDao,
        deviceSocModel = deviceSocModel,
        ioDispatcher = Dispatchers.IO,
        localRuntime = localRuntime
    )
}
