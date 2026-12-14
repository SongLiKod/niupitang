package com.niupitang.domain.usecase

import java.util.Locale

/** 语音确认阶段的回答。 */
enum class VoiceConfirmation { CONFIRM, RETRY, CANCEL, EDIT, UNKNOWN }

/**
 * 解析「确定 / 重新说 / 取消」这类短回答。
 *
 * 只用于语音页已经读出任务摘要、等待用户确认的场景，不参与任务内容解析。
 * 确认阶段会限制回答长度，避免把「我确定明天下午三点……」这种任务句误判成确认。
 */
object VoiceConfirmationParser {

    private val cancelOnly = setOf(
        "取消", "取消吧", "算了", "不用了", "不要了", "退出", "结束", "先不设置", "不设置",
    )

    private val cancelWords = listOf(
        "取消", "算了", "不用", "不要", "先不", "退出", "结束", "不设置",
    )

    private val retryWords = listOf(
        "不确定", "重新说", "重新听", "再说一次", "再说一遍", "重说", "重来", "不对", "错了",
        "重新设置", "换一个", "不好", "不行",
    )

    private val editWords = listOf("修改", "编辑", "改一下", "打开编辑")

    private val confirmExact = setOf(
        "确定", "确认", "可以", "好的", "好", "行", "对", "嗯", "没问题", "就这样",
        "设置", "创建", "保存", "继续", "是的", "我确定", "ok", "okay",
        "确定吧", "确认吧", "好的吧", "可以吧", "行吧", "就这样吧", "设置吧", "创建吧",
        "保存吧", "继续吧", "确定设置", "确认设置", "确定设置吧", "确认设置吧", "好的设置", "好的设置吧",
        "确定一下", "确认一下", "嗯嗯", "对对", "可以可以", "好呀", "好滴",
    )

    /** 任务输入阶段只说「取消 / 算了」时退出语音，而不是创建名为「取消」的任务。 */
    fun isCancelCommand(text: String): Boolean {
        val normalized = normalize(text)
        return normalized in cancelOnly
    }

    fun parse(text: String): VoiceConfirmation {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return VoiceConfirmation.UNKNOWN

        if (cancelWords.any { normalized.contains(it) }) return VoiceConfirmation.CANCEL
        if (retryWords.any { normalized.contains(it) }) return VoiceConfirmation.RETRY
        if (editWords.any { normalized.contains(it) }) return VoiceConfirmation.EDIT

        // 确认只接受固定的短回答；长句更像任务内容，宁可再问一次。
        if (normalized in confirmExact) return VoiceConfirmation.CONFIRM
        return VoiceConfirmation.UNKNOWN
    }

    private fun normalize(text: String): String = text
        .filter { it.isLetterOrDigit() }
        .lowercase(Locale.ROOT)
}
