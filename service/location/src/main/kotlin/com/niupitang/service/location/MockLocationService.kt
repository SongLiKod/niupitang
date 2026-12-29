package com.niupitang.service.location

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MockLocationService : Service() {
    @Inject lateinit var controller: MockLocationController
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val lat = intent?.getDoubleExtra(EXTRA_LAT, 39.9087) ?: 39.9087
        val lng = intent?.getDoubleExtra(EXTRA_LNG, 116.3975) ?: 116.3975
        val interval = intent?.getLongExtra(EXTRA_INTERVAL, 1000L) ?: 1000L
        createChannel()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else 0,
        )
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                if (!controller.applyOnce(lat, lng)) {
                    controller.markServiceStopped()
                    stopSelf()
                    break
                }
                delay(interval.coerceAtLeast(500L))
            }
        }
        return START_STICKY
    }

    private fun notification(): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(com.niupitang.service.location.R.drawable.ic_mock_location)
            .setContentTitle("模拟位置运行中")
            .setContentText("仅供开发测试；关闭后立即恢复真实位置")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "模拟位置", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onDestroy() {
        job?.cancel()
        runCatching { controller.restoreReal() }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "mock_location"
        private const val NOTIFICATION_ID = 8300
        private const val EXTRA_LAT = "lat"
        private const val EXTRA_LNG = "lng"
        private const val EXTRA_INTERVAL = "interval"

        fun start(context: Context, lat: Double, lng: Double, intervalMs: Long): Boolean =
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, MockLocationService::class.java)
                        .putExtra(EXTRA_LAT, lat)
                        .putExtra(EXTRA_LNG, lng)
                        .putExtra(EXTRA_INTERVAL, intervalMs),
                )
            }.isSuccess

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, MockLocationService::class.java)) }
        }
    }
}
