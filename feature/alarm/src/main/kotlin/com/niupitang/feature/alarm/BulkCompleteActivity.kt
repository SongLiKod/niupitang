package com.niupitang.feature.alarm

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.theme.SugarTheme
import com.niupitang.service.alarmcore.BulkReminderActionReceiver

/** 从通知组汇总点“全部完成”时，先落到这里确认，避免一次误触完成所有提醒。 */
class BulkCompleteActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SugarTheme {
                SugarConfirmDialog(
                    title = "全部完成？",
                    message = "会完成当前所有正在催办的提醒（包括拉丝/糊住档）。" +
                        "如果只想处理普通提醒，返回后逐条完成更稳妥。",
                    confirmText = "全部完成",
                    danger = true,
                    onConfirm = {
                        sendBroadcast(
                            Intent(this, BulkReminderActionReceiver::class.java).setAction(
                                BulkReminderActionReceiver.ACTION_COMPLETE_ALL,
                            ),
                        )
                        finish()
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }
}
