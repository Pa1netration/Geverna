package com.geverna.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.geverna.data.localruntime.DeviceSocResolver
import com.geverna.data.localruntime.LocalEngineHolder
import com.geverna.data.localruntime.LocalRuntime
import com.geverna.data.localruntime.LocalRuntimeImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LocalRuntimeModule {
    @Provides
    @Singleton
    fun provideLocalRuntime(
        @ApplicationContext context: Context,
        @DeviceSocModel deviceSocModel: String
    ): LocalRuntime = LocalEngineHolder(LocalRuntimeImpl(context, deviceSocModel))

    @Provides
    @Singleton
    @DeviceSocModel
    fun provideDeviceSocModel(
        @ApplicationContext context: Context
    ): String = DeviceSocResolver.resolve(context)
}
