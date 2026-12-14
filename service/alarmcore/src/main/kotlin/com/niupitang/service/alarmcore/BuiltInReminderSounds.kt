package com.niupitang.service.alarmcore

import android.content.Context
import android.net.Uri
import com.niupitang.domain.model.SoundSelection
import java.io.File

data class BuiltInReminderSound(
    val id: String,
    val title: String,
    val line: String,
    val resId: Int,
)

/**
 * 内置语音提示。
 *
 * 这里保留全部 17 条语音场景，但把文案改成中性短句；实际音频由系统 TTS
 * 在本地生成到 cacheDir，不再播放旧版「好不好呀」的预录音频。
 */
object BuiltInReminderSounds {
    val all: List<BuiltInReminderSound> = listOf(
        BuiltInReminderSound(
            id = "wake_up",
            title = "起床提醒",
            line = "该起床了。",
            resId = R.raw.voice_wake_up,
        ),
        BuiltInReminderSound(
            id = "clock_in",
            title = "上班打卡",
            line = "该上班打卡了。",
            resId = R.raw.voice_clock_in,
        ),
        BuiltInReminderSound(
            id = "clock_out",
            title = "下班打卡",
            line = "该下班打卡了。",
            resId = R.raw.voice_clock_out,
        ),
        BuiltInReminderSound(
            id = "meeting",
            title = "开会提醒",
            line = "该开会了。",
            resId = R.raw.voice_meeting,
        ),
        BuiltInReminderSound(
            id = "leave_home",
            title = "出门提醒",
            line = "该出门了，请带好钥匙和手机。",
            resId = R.raw.voice_leave_home,
        ),
        BuiltInReminderSound(
            id = "rest_break",
            title = "休息提醒",
            line = "该休息一下了。",
            resId = R.raw.voice_rest_break,
        ),
        BuiltInReminderSound(
            id = "drink_water",
            title = "喝水提醒",
            line = "该喝水了。",
            resId = R.raw.voice_drink_water,
        ),
        BuiltInReminderSound(
            id = "medicine",
            title = "吃药提醒",
            line = "该吃药了。",
            resId = R.raw.voice_medicine,
        ),
        BuiltInReminderSound(
            id = "workout",
            title = "运动提醒",
            line = "该运动了。",
            resId = R.raw.voice_workout,
        ),
        BuiltInReminderSound(
            id = "focus",
            title = "专注提醒",
            line = "开始专注。",
            resId = R.raw.voice_focus,
        ),
        BuiltInReminderSound(
            id = "sleep",
            title = "睡觉提醒",
            line = "该睡觉了。",
            resId = R.raw.voice_sleep,
        ),
        BuiltInReminderSound(
            id = "stuck",
            title = "任务提醒",
            line = "到时间了，请处理当前提醒。",
            resId = R.raw.voice_stuck,
        ),
        BuiltInReminderSound(
            id = "dont_ignore",
            title = "催办提醒",
            line = "请处理当前提醒。",
            resId = R.raw.voice_dont_ignore,
        ),
        BuiltInReminderSound(
            id = "finish_first",
            title = "完成再休息",
            line = "请先完成当前任务，再休息。",
            resId = R.raw.voice_finish_first,
        ),
        BuiltInReminderSound(
            id = "l4_stuck",
            title = "强提醒",
            line = "当前任务尚未完成，请先处理。",
            resId = R.raw.voice_l4_stuck,
        ),
        BuiltInReminderSound(
            id = "snooze_ok",
            title = "稍后提醒",
            line = "已稍后提醒。",
            resId = R.raw.voice_snooze_ok,
        ),
        BuiltInReminderSound(
            id = "praise",
            title = "完成提醒",
            line = "任务已完成。",
            resId = R.raw.voice_praise,
        ),
    )

    fun find(id: String?): BuiltInReminderSound? = all.firstOrNull { it.id == id }

    fun fromSelection(value: String?): BuiltInReminderSound? =
        find(SoundSelection.builtInId(value))

    /** 系统 TTS 生成的本地音频；还没生成好时返回 null，调用方回落到系统闹钟音。 */
    fun generatedFile(context: Context, sound: BuiltInReminderSound): File =
        File(context.cacheDir, "builtin_voice/${sound.id}_${sound.line.hashCode()}.wav")

    fun uri(context: Context, sound: BuiltInReminderSound): Uri? =
        generatedFile(context, sound)
            .takeIf { it.length() > 0L }
            ?.let(Uri::fromFile)
}
