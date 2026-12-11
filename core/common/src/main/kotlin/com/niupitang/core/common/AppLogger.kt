package com.niupitang.core.common

/** 轻量日志抽象；Debug 全量、Release 只保留 WARN 以上由实现决定。 */
interface AppLogger {
    fun d(tag: String, message: String, throwable: Throwable? = null)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}

object NoopLogger : AppLogger {
    override fun d(tag: String, message: String, throwable: Throwable?) = Unit
    override fun w(tag: String, message: String, throwable: Throwable?) = Unit
    override fun e(tag: String, message: String, throwable: Throwable?) = Unit
}
