package com.niupitang.service.location

import com.niupitang.domain.model.TaskMockLocationHook
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LocationModule {
    @Binds
    @Singleton
    abstract fun bindTaskMockLocationHook(impl: TaskMockLocationCoordinator): TaskMockLocationHook
}
