package com.niupitang.app

import android.content.Context
import com.niupitang.core.common.AppLogger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemDefaultZone()

    @Provides
    @Singleton
    fun provideAppLogger(@ApplicationContext context: Context): AppLogger = AndroidLogger(context)
}

private class AndroidLogger(private val context: Context) : AppLogger {
    override fun d(tag: String, message: String, throwable: Throwable?) {
        if (com.niupitang.app.BuildConfig.DEBUG) {
            android.util.Log.d(tag, message, throwable)
        }
    }

    override fun w(tag: String, message: String, throwable: Throwable?) {
        android.util.Log.w(tag, message, throwable)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        android.util.Log.e(tag, message, throwable)
    }
}
