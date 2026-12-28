package com.niupitang.core.design.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** 1.5dp 线性描边、圆角端点、24dp 网格的自绘图标，不使用通用 Material 图标。 */
object SugarIcons {
    val Today: ImageVector = icon("sugar_today") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(6f, 4f); lineTo(18f, 4f)
            moveTo(6f, 20f); lineTo(18f, 20f)
            moveTo(7f, 4f); curveTo(7f, 9f, 11f, 10f, 12f, 12f)
            curveTo(13f, 10f, 17f, 9f, 17f, 4f)
            moveTo(7f, 20f); curveTo(7f, 15f, 11f, 14f, 12f, 12f)
            curveTo(13f, 14f, 17f, 15f, 17f, 20f)
        }
    }

    val Tasks: ImageVector = icon("sugar_tasks") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 18f); lineTo(14f, 18f)
            moveTo(2.5f, 5f); lineTo(3.8f, 6.3f); lineTo(5.8f, 3.8f)
            moveTo(2.5f, 11f); lineTo(3.8f, 12.3f); lineTo(5.8f, 9.8f)
            moveTo(2.5f, 17f); lineTo(3.8f, 18.3f); lineTo(5.8f, 15.8f)
        }
    }

    val Log: ImageVector = icon("sugar_log") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(4f, 6f); lineTo(4f, 20f); lineTo(20f, 20f); lineTo(20f, 6f)
            moveTo(8f, 3f); lineTo(8f, 8f)
            moveTo(16f, 3f); lineTo(16f, 8f)
            moveTo(4f, 10f); lineTo(20f, 10f)
            moveTo(7.5f, 13.5f); lineTo(9f, 15f); lineTo(11.5f, 12.2f)
        }
    }

    val Settings: ImageVector = icon("sugar_settings") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 3f)
            lineTo(19f, 7f); lineTo(19f, 17f); lineTo(12f, 21f); lineTo(5f, 17f); lineTo(5f, 7f); close()
            moveTo(12f, 8f); lineTo(12f, 16f)
            moveTo(8f, 12f); lineTo(16f, 12f)
        }
    }

    val Mic: ImageVector = icon("sugar_mic") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 3f)
            curveTo(10.3f, 3f, 9f, 4.3f, 9f, 6f)
            lineTo(9f, 12f)
            curveTo(9f, 13.7f, 10.3f, 15f, 12f, 15f)
            curveTo(13.7f, 15f, 15f, 13.7f, 15f, 12f)
            lineTo(15f, 6f)
            curveTo(15f, 4.3f, 13.7f, 3f, 12f, 3f)
            close()
            moveTo(5.5f, 11.5f)
            curveTo(5.5f, 15.1f, 8.4f, 18f, 12f, 18f)
            curveTo(15.6f, 18f, 18.5f, 15.1f, 18.5f, 11.5f)
            moveTo(12f, 18f)
            lineTo(12f, 21f)
            moveTo(9f, 21f)
            lineTo(15f, 21f)
        }
    }

    val Add: ImageVector = icon("sugar_add") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Back: ImageVector = icon("sugar_back") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
        }
    }

    val Close: ImageVector = icon("sugar_close") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val Check: ImageVector = icon("sugar_check") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(4.5f, 12.5f); lineTo(9.5f, 17.5f); lineTo(19.5f, 6.5f)
        }
    }

    val Clock: ImageVector = icon("sugar_clock") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
            curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); close()
            moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
        }
    }

    val Bell: ImageVector = icon("sugar_bell") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(6f, 16f); lineTo(6f, 10f)
            curveTo(6f, 6.7f, 8.7f, 4f, 12f, 4f)
            curveTo(15.3f, 4f, 18f, 6.7f, 18f, 10f)
            lineTo(18f, 16f); lineTo(20f, 18f); lineTo(4f, 18f); close()
            moveTo(10f, 21f); lineTo(14f, 21f)
        }
    }

    val Shield: ImageVector = icon("sugar_shield") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11f)
            curveTo(19f, 16f, 16f, 19f, 12f, 21f)
            curveTo(8f, 19f, 5f, 16f, 5f, 11f); lineTo(5f, 6f); close()
            moveTo(9f, 11.5f); lineTo(11.2f, 13.7f); lineTo(15.5f, 9.2f)
        }
    }

    val Lab: ImageVector = icon("sugar_lab") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(9f, 3f); lineTo(15f, 3f)
            moveTo(10f, 3f); lineTo(10f, 9f); lineTo(5f, 19f)
            curveTo(4.4f, 20.4f, 5.4f, 21f, 6.5f, 21f); lineTo(17.5f, 21f)
            curveTo(18.6f, 21f, 19.6f, 20.4f, 19f, 19f); lineTo(14f, 9f); lineTo(14f, 3f)
            moveTo(7.5f, 15f); lineTo(16.5f, 15f)
        }
    }

    val Location: ImageVector = icon("sugar_location") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 21f)
            curveTo(12f, 21f, 19f, 14.5f, 19f, 9.5f)
            curveTo(19f, 5.6f, 15.9f, 3f, 12f, 3f)
            curveTo(8.1f, 3f, 5f, 5.6f, 5f, 9.5f)
            curveTo(5f, 14.5f, 12f, 21f, 12f, 21f); close()
            moveTo(12f, 7f)
            curveTo(13.4f, 7f, 14.5f, 8.1f, 14.5f, 9.5f)
            curveTo(14.5f, 10.9f, 13.4f, 12f, 12f, 12f)
            curveTo(10.6f, 12f, 9.5f, 10.9f, 9.5f, 9.5f)
            curveTo(9.5f, 8.1f, 10.6f, 7f, 12f, 7f); close()
        }
    }

    val Download: ImageVector = icon("sugar_download") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 3f); lineTo(12f, 15f)
            moveTo(7f, 10f); lineTo(12f, 15f); lineTo(17f, 10f)
            moveTo(4f, 19f); lineTo(20f, 19f)
        }
    }

    val Upload: ImageVector = icon("sugar_upload") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(12f, 16f); lineTo(12f, 4f)
            moveTo(7f, 9f); lineTo(12f, 4f); lineTo(17f, 9f)
            moveTo(4f, 20f); lineTo(20f, 20f)
        }
    }

    val Delete: ImageVector = icon("sugar_delete") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
            moveTo(7f, 7f); lineTo(8f, 21f); lineTo(16f, 21f); lineTo(17f, 7f)
            moveTo(10f, 11f); lineTo(10f, 17f)
            moveTo(14f, 11f); lineTo(14f, 17f)
        }
    }

    val Edit: ImageVector = icon("sugar_edit") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(4f, 20f); lineTo(5f, 15f); lineTo(16f, 4f); lineTo(20f, 8f); lineTo(9f, 19f); close()
            moveTo(14f, 6f); lineTo(18f, 10f)
        }
    }

    val Copy: ImageVector = icon("sugar_copy") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(8f, 8f); lineTo(20f, 8f); lineTo(20f, 20f); lineTo(8f, 20f); close()
            moveTo(4f, 16f); lineTo(4f, 4f); lineTo(16f, 4f)
        }
    }

    val ChevronRight: ImageVector = icon("sugar_chevron_right") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f)
        }
    }

    val ChevronDown: ImageVector = icon("sugar_chevron_down") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(5f, 9f); lineTo(12f, 16f); lineTo(19f, 9f)
        }
    }

    val Apps: ImageVector = icon("sugar_apps") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
            moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
            moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
            moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
        }
    }

    val Info: ImageVector = icon("sugar_info") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
            curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f); close()
            moveTo(12f, 11f); lineTo(12f, 17f)
            moveTo(12f, 7.5f); lineTo(12f, 7.6f)
        }
    }

    val Pause: ImageVector = icon("sugar_pause") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(8f, 5f); lineTo(8f, 19f)
            moveTo(16f, 5f); lineTo(16f, 19f)
        }
    }

    val Play: ImageVector = icon("sugar_play") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(7f, 4f); lineTo(20f, 12f); lineTo(7f, 20f); close()
        }
    }

    val Sun: ImageVector = icon("sugar_sun") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(16.5f, 12f)
            curveTo(16.5f, 14.49f, 14.49f, 16.5f, 12f, 16.5f)
            curveTo(9.51f, 16.5f, 7.5f, 14.49f, 7.5f, 12f)
            curveTo(7.5f, 9.51f, 9.51f, 7.5f, 12f, 7.5f)
            curveTo(14.49f, 7.5f, 16.5f, 9.51f, 16.5f, 12f); close()
            moveTo(12f, 2f); lineTo(12f, 4.5f)
            moveTo(12f, 19.5f); lineTo(12f, 22f)
            moveTo(2f, 12f); lineTo(4.5f, 12f)
            moveTo(19.5f, 12f); lineTo(22f, 12f)
            moveTo(4.9f, 4.9f); lineTo(6.7f, 6.7f)
            moveTo(17.3f, 17.3f); lineTo(19.1f, 19.1f)
            moveTo(19.1f, 4.9f); lineTo(17.3f, 6.7f)
            moveTo(6.7f, 17.3f); lineTo(4.9f, 19.1f)
        }
    }

    val Moon: ImageVector = icon("sugar_moon") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(20f, 14.5f)
            curveTo(18.9f, 18.4f, 15.3f, 21f, 11.2f, 21f)
            curveTo(6.1f, 21f, 2f, 16.9f, 2f, 11.8f)
            curveTo(2f, 7.7f, 4.6f, 4.1f, 8.5f, 3f)
            curveTo(7.2f, 6.5f, 8f, 10.4f, 10.5f, 12.5f)
            curveTo(13f, 14.7f, 16.6f, 15.3f, 20f, 14.5f); close()
        }
    }

    /** 请假管理：日历里带暂停标记，避免和深色主题的月亮图标混淆。 */
    val Leave: ImageVector = icon("sugar_leave") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(5f, 6f); lineTo(19f, 6f); lineTo(19f, 20f); lineTo(5f, 20f); close()
            moveTo(8f, 3f); lineTo(8f, 7f)
            moveTo(16f, 3f); lineTo(16f, 7f)
            moveTo(5f, 10.5f); lineTo(19f, 10.5f)
            moveTo(10f, 13.5f); lineTo(10f, 17f)
            moveTo(14f, 13.5f); lineTo(14f, 17f)
        }
    }

    /** 全屏提醒样式：画框里的山景与太阳。 */
    val Style: ImageVector = icon("sugar_style") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(4f, 15.5f); lineTo(9f, 10.5f); lineTo(13f, 14.5f); lineTo(16f, 11.5f); lineTo(20f, 15.5f)
            moveTo(9.2f, 8.5f); curveTo(9.7f, 8.5f, 10.1f, 8.9f, 10.1f, 9.4f)
            curveTo(10.1f, 9.9f, 9.7f, 10.3f, 9.2f, 10.3f)
            curveTo(8.7f, 10.3f, 8.3f, 9.9f, 8.3f, 9.4f)
            curveTo(8.3f, 8.9f, 8.7f, 8.5f, 9.2f, 8.5f); close()
        }
    }

    val More: ImageVector = icon("sugar_more") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(5f, 12f); lineTo(5.1f, 12f)
            moveTo(12f, 12f); lineTo(12.1f, 12f)
            moveTo(19f, 12f); lineTo(19.1f, 12f)
        }
    }

    /** 临时静音：斜线划过的铃铛。 */
    val Mute: ImageVector = icon("sugar_mute") {
        path(
            stroke = stroke(),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            moveTo(6f, 16f); lineTo(6f, 10f)
            curveTo(6f, 6.7f, 8.7f, 4f, 12f, 4f)
            curveTo(15.3f, 4f, 18f, 6.7f, 18f, 10f)
            lineTo(18f, 16f); lineTo(20f, 18f); lineTo(4f, 18f); close()
            moveTo(10f, 21f); lineTo(14f, 21f)
            moveTo(4f, 4f); lineTo(20f, 20f)
        }
    }
}

private fun stroke() = SolidColor(Color.Black)

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()
