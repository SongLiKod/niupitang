package com.niupitang.service.alarmcore

import com.niupitang.domain.engine.NagGate
import com.niupitang.domain.engine.SceneDetector
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderMuteScheduler
import com.niupitang.domain.model.ReminderScheduler
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.usecase.TaskCompletionAnnouncer
import com.niupitang.domain.usecase.VoicePrompt
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmCoreModule {
    @Binds @Singleton
    abstract fun bindScheduler(impl: AlarmScheduler): ReminderScheduler

    @Binds @Singleton
    abstract fun bindTaskCompletionAnnouncer(
        impl: SugarTaskCompletionAnnouncer,
    ): TaskCompletionAnnouncer

    @Binds @Singleton
    abstract fun bindVoicePrompt(impl: VoicePromptPlayer): VoicePrompt

    @Binds @Singleton
    abstract fun bindMuteScheduler(impl: MuteAlarmScheduler): ReminderMuteScheduler

    companion object {
        @Provides @Singleton
        fun provideDailyDigestScheduler(): DailyDigestScheduler = DailyDigestScheduler()

        @Provides @Singleton
        fun provideNagGate(
            clock: Clock,
            settingsRepository: SettingsRepository,
            muteWindowRepository: MuteWindowRepository,
            sceneDetector: SceneDetector,
        ): NagGate = NagGate(clock, settingsRepository, muteWindowRepository, sceneDetector)
    }
}
