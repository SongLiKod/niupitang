package com.niupitang.service.launcher

import com.niupitang.domain.engine.SceneDetector
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LauncherModule {
    @Binds @Singleton
    abstract fun bindSceneDetector(impl: SceneDetectorImpl): SceneDetector
}
