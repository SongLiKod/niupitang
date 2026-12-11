package com.niupitang.data.applink

import com.niupitang.domain.model.AppLinkConfigRepository
import com.niupitang.domain.model.InstalledAppsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppLinkModule {
    @Binds @Singleton
    abstract fun bindConfigRepository(impl: AppLinkConfigRepositoryImpl): AppLinkConfigRepository

    @Binds @Singleton
    abstract fun bindInstalledApps(impl: InstalledAppsRepositoryImpl): InstalledAppsRepository
}
