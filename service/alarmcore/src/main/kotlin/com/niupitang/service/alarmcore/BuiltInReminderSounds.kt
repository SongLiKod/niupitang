package com.niupitang.service.alarmcore

import android.content.Context
import android.net.Uri
import com.niupitang.domain.model.SoundSelection

data class BuiltInReminderSound(
    val id: String,
    val title: String,
    val line: String,
    val resId: Int,
)

/** App 内置的牛皮糖语音提示音；新增音频时在 res/raw 放文件并在这里登记。 */
object BuiltInReminderSounds {
    val all: List<BuiltInReminderSound> = listOf(
        BuiltInReminderSound(
            id = "wake_up",
            title = "起床啦",
            line = "起床啦，别赖床啦。伸个懒腰，今天也要甜甜的哦。",
            resId = R.raw.voice_wake_up,
        ),
        BuiltInReminderSound(
            id = "clock_in",
            title = "上班打卡",
            line = "早呀，打卡成功啦。今天第一件事，先做掉它，好不好？",
            resId = R.raw.voice_clock_in,
        ),
        BuiltInReminderSound(
            id = "clock_out",
            title = "下班打卡",
            line = "下班咯，打卡成功。今天的任务都收好尾了吗？可别留小尾巴呀。",
            resId = R.raw.voice_clock_out,
        ),
        BuiltInReminderSound(
            id = "meeting",
            title = "开会啦",
            line = "开会啦，快收收心。别让大家等你哦。",
            resId = R.raw.voice_meeting,
        ),
        BuiltInReminderSound(
            id = "leave_home",
            title = "出门啦",
            line = "要出门啦，钥匙手机带好哦。别落下小尾巴呀。",
            resId = R.raw.voice_leave_home,
        ),
        BuiltInReminderSound(
            id = "rest_break",
            title = "该歇会儿啦",
            line = "忙这么久啦，起来活动一下嘛。喝口水，伸伸懒腰，好不好？",
            resId = R.raw.voice_rest_break,
        ),
        BuiltInReminderSound(
            id = "drink_water",
            title = "喝水啦",
            line = "该喝水啦，嘴巴干不干呀？去接一杯，甜甜地喝一口。",
            resId = R.raw.voice_drink_water,
        ),
        BuiltInReminderSound(
            id = "medicine",
            title = "吃药啦",
            line = "该吃药啦，别忘了哦。乖乖吃完，身体才会棒棒的。",
            resId = R.raw.voice_medicine,
        ),
        BuiltInReminderSound(
            id = "workout",
            title = "运动啦",
            line = "该运动啦，动起来嘛。出点汗，整个人都精神啦。",
            resId = R.raw.voice_workout,
        ),
        BuiltInReminderSound(
            id = "focus",
            title = "专注啦",
            line = "开始专注啦，手机先放一边。就二十五分钟，好不好？",
            resId = R.raw.voice_focus,
        ),
        BuiltInReminderSound(
            id = "sleep",
            title = "该睡觉啦",
            line = "该睡觉啦，手机放一边。今天辛苦啦，甜甜地睡一觉吧。",
            resId = R.raw.voice_sleep,
        ),
        BuiltInReminderSound(
            id = "stuck",
            title = "糖黏上了",
            line = "到点啦，牛皮糖黏上你啦。别跑嘛，就做五分钟，好不好？",
            resId = R.raw.voice_stuck,
        ),
        BuiltInReminderSound(
            id = "dont_ignore",
            title = "别装没看见",
            line = "别装没看见嘛，我都盯你半天啦。先把它哄好，好不好？",
            resId = R.raw.voice_dont_ignore,
        ),
        BuiltInReminderSound(
            id = "finish_first",
            title = "完成再休息",
            line = "先完成，再休息嘛。牛皮糖还没松口呢，再坚持一下下。",
            resId = R.raw.voice_finish_first,
        ),
        BuiltInReminderSound(
            id = "l4_stuck",
            title = "糊住了",
            line = "哎呀，糊住啦，跑不掉咯。先把我办掉，再去做别的，好不好？",
            resId = R.raw.voice_l4_stuck,
        ),
        BuiltInReminderSound(
            id = "snooze_ok",
            title = "可以稍后",
            line = "好啦，可以稍后。但牛皮糖会记得哦，别忘啦。",
            resId = R.raw.voice_snooze_ok,
        ),
        BuiltInReminderSound(
            id = "praise",
            title = "糖化了",
            line = "哇，这次不错嘛。糖化了，甜甜的，继续呀。",
            resId = R.raw.voice_praise,
        ),
    )

    /** 完成播报，不进入提醒铃声列表。 */
    val completion: BuiltInReminderSound = BuiltInReminderSound(
        id = "complete",
        title = "完成啦，糖化了",
        line = "完成啦，糖化了。哎呀，真棒呀。",
        resId = R.raw.voice_complete,
    )

    fun find(id: String?): BuiltInReminderSound? = all.firstOrNull { it.id == id }

    fun fromSelection(value: String?): BuiltInReminderSound? =
        find(SoundSelection.builtInId(value))

    fun uri(context: Context, sound: BuiltInReminderSound): Uri =
        Uri.parse("android.resource://${context.packageName}/${sound.resId}")
}
