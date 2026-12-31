package com.geverna.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.geverna.data.context.ModelCapacityCache
import com.geverna.data.database.dao.ChatPlatformModelV2Dao
import com.geverna.data.database.dao.PlatformV2Dao
import com.geverna.data.datastore.SettingDataSource
import com.geverna.data.repository.SettingRepository
import com.geverna.data.repository.SettingRepositoryImpl
import com.geverna.data.security.AndroidSecretVault
import com.geverna.data.security.SecretVault
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SettingRepositoryModule {

    @Provides
    @Singleton
    fun provideSecretVault(androidSecretVault: AndroidSecretVault): SecretVault = androidSecretVault

    @Provides
    @Singleton
    fun provideSettingRepository(
        settingDataSource: SettingDataSource,
        platformV2Dao: PlatformV2Dao,
        chatPlatformModelV2Dao: ChatPlatformModelV2Dao,
        secretVault: SecretVault,
        modelCapacityCache: ModelCapacityCache
    ): SettingRepository = SettingRepositoryImpl(
        settingDataSource,
        platformV2Dao,
        chatPlatformModelV2Dao,
        secretVault,
        modelCapacityCache
    )
}
