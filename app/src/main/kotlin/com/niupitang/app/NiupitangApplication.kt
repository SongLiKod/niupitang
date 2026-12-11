package com.niupitang.app

import android.app.Application
import com.niupitang.domain.usecase.RescheduleAllUseCase
import com.niupitang.service.alarmcore.DailyDigestScheduler
import com.niupitang.service.alarmcore.NotificationFactory
import com.niupitang.service.alarmcore.RecoveryWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class NiupitangApplication : Application() {

    @Inject lateinit var rescheduleAll: RescheduleAllUseCase
    @Inject lateinit var digestScheduler: DailyDigestScheduler
    @Inject lateinit var notificationFactory: NotificationFactory

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        runCatching { notificationFactory.createChannels() }
        scope.launch {
            runCatching { rescheduleAll() }
            runCatching { digestScheduler.scheduleNext(this@NiupitangApplication) }
            runCatching { RecoveryWorker.schedule(this@NiupitangApplication) }
        }
    }
}
