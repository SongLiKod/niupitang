package com.niupitang.feature.settings

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val version = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "1.0.0"

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("关于牛皮糖", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    SugarCard(
                        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MascotSugar(stretch = 1.35f, modifier = Modifier.width(120.dp).height(68.dp))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("牛皮糖", style = SugarText.largeTitle, color = colors.ink)
                                Text("黏住了，就甩不掉", color = colors.caramel, fontSize = 12.sp)
                                Text("v$version", color = colors.ink2, fontSize = 11.sp)
                            }
                        }
                    }
                }
                item { SugarSectionTitle("它是什么") }
                item {
                    Text(
                        "一个不点完成就不走的顽固提醒。到点持续弹、反复催，必要时打开目标应用；只有完成、稍后或跳过今天能让它闭嘴。它不替你打卡、不代填、不绕过任何风控，也不做云端同步。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
                item { SugarSectionTitle("隐私与数据") }
                item {
                    Text(
                        "所有任务、记录与设置只存在本机（Room + DataStore）。导出 JSON 由你手动选择保存位置；崩溃上报默认关闭；不接入第三方广告或统计 SDK。模拟定位模块默认关闭，开启后也不会上传位置。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
                item { SugarSectionTitle("可靠性说明") }
                item {
                    Text(
                        "精确闹钟负责到点唤醒；前台服务负责响铃与催办；Full-Screen Intent、悬浮窗和常驻通知三层兜底。系统「强行停止」会清空所有闹钟，这是 Android 的固有行为，重新打开 App 后会重排。厂商省电策略可能杀后台，建议在权限自检页逐项开启。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
                item {
                    Text(
                        "优先使用系统原生能力；拒绝任何权限时都会降级而不是崩溃。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
                item { SugarSectionTitle("免责声明") }
                item {
                    SugarCard(
                        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text(
                            legalDisclaimer(),
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
                item { SugarSectionTitle("开源与致谢") }
                item {
                    Text(
                        "Jetpack Compose · Hilt · Room · DataStore · WorkManager · kotlinx.serialization。\n" +
                            "字体：思源宋体 / Noto Serif SC（标题），系统无衬线（正文）。\n" +
                            "图标与糖丝、撕角卡片均为本项目自绘，不使用通用 Material 图标。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
                item {
                    SugarCard(
                        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page, vertical = 8.dp),
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Text("权限自检入口", color = colors.ink, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("如果发现提醒不到、不响或锁屏不弹，先去自检页。", color = colors.ink2, fontSize = 11.sp)
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.material3.TextButton(onClick = onPermissions) {
                            Text("打开权限自检", color = colors.caramel, fontSize = 12.sp)
                        }
                    }
                }
                item {
                    Text(
                        "© 2026 牛皮糖 · 不卖萌，只负责烦到你动手。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

private fun legalDisclaimer() = buildAnnotatedString {
    append("本软件为个人兴趣爱好开发产物，仅供个人学习、娱乐、非商业性质免费使用。本人对本软件享有全部合法知识产权，")
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
        append("未经作者本人书面许可，任何单位及个人不得对本软件进行二次开发、修改、复刻、衍生创作，不得将本软件及相关资源用于商业盈利、引流变现、付费售卖等一切牟利行为")
    }
    append("，严禁任何违规商用、二次开发及非法传播行为。本软件无任何商业用途及商业服务属性，使用者在使用本软件的过程中，需自觉遵守当地法律法规及网络使用规范。因违规使用、私自篡改软件内容、非法商用、不当操作软件所造成的一切直接或间接损失、法律责任、纠纷风险等，均由使用者本人自行承担，软件作者不承担任何连带法律责任与相关后果。凡下载、安装、使用本软件，即代表本人已完整阅读、理解并自愿接受本声明全部条款。")
}
