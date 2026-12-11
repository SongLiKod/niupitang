package com.niupitang.core.design.component

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText

/** 仅供声音选择 UI 使用的哨兵 key，不会写进设置或任务表。 */
object SugarSoundPickerKeys {
    const val INHERIT = "__inherit__"
    const val SYSTEM_PICKER = "__system_picker__"
}

data class SugarSoundOption(
    val key: String,
    val title: String,
    val subtitle: String,
    val previewUri: String? = null,
    val section: String? = null,
)

@Composable
fun SugarSoundPickerDialog(
    title: String,
    subtitle: String,
    selectedKey: String?,
    options: List<SugarSoundOption>,
    onSelect: (SugarSoundOption) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
) {
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val preview = remember(context) { SoundPreviewPlayer(context.applicationContext) }
    DisposableEffect(preview) {
        onDispose { preview.stop() }
    }

    Dialog(onDismissRequest = onDismiss) {
        SugarCard(
            Modifier.fillMaxWidth().heightIn(max = 620.dp),
            contentPadding = PaddingValues(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = SugarText.topTitle, color = colors.ink)
                    Text(subtitle, color = colors.ink2, fontSize = 11.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(SugarIcons.Close, contentDescription = "关闭", tint = colors.ink2)
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                var lastSection: String? = null
                options.forEach { option ->
                    if (option.section != null && option.section != lastSection) {
                        item(key = "section-${option.section}") {
                            Text(
                                option.section,
                                color = colors.caramel,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 2.dp),
                            )
                        }
                        lastSection = option.section
                    }
                    item(key = option.key) {
                        SugarSoundOptionRow(
                            title = option.title,
                            subtitle = option.subtitle,
                            selected = option.key == selectedKey,
                            onClick = { onSelect(option) },
                            onPreview = option.previewUri?.let { uri ->
                                { preview.play(uri) }
                            },
                        )
                    }
                }
            }
            if (note != null) {
                Text(
                    note,
                    color = colors.ink2,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(start = 10.dp, top = 6.dp),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = colors.ink2)
                }
            }
        }
    }
}

@Composable
private fun SugarSoundOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    onPreview: (() -> Unit)? = null,
) {
    val colors = LocalSugarColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) colors.caramel.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .border(1.5.dp, if (selected) colors.caramel else colors.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(10.dp).background(colors.caramel, CircleShape))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontSize = 13.sp)
            Text(
                subtitle,
                color = colors.ink2,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onPreview != null) {
            IconButton(onClick = onPreview) {
                Icon(
                    SugarIcons.Play,
                    contentDescription = "试听$title",
                    tint = colors.caramel,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private class SoundPreviewPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    fun play(uriString: String) {
        stop()
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val mp = MediaPlayer()
        val started = runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            mp.setDataSource(context, uri)
            mp.prepare()
            mp.start()
        }.isSuccess
        if (started) player = mp else mp.release()
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }
}
