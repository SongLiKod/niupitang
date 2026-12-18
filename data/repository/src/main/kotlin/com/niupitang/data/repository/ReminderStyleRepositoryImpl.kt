package com.niupitang.data.repository

import android.content.Context
import com.niupitang.data.database.ReminderStyleDao
import com.niupitang.data.database.ReminderStyleEntity
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.BackgroundScaleMode
import com.niupitang.domain.model.ReminderBackgroundType
import com.niupitang.domain.model.ReminderStyle
import com.niupitang.domain.model.ReminderStyleCategory
import com.niupitang.domain.model.ReminderStyleOrigin
import com.niupitang.domain.model.ReminderStyleRepository
import com.niupitang.domain.model.builtInReminderStyles
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderStyleRepositoryImpl @Inject constructor(
    private val dao: ReminderStyleDao,
    @ApplicationContext private val context: Context,
) : ReminderStyleRepository {

    private val builtIns = builtInReminderStyles()

    override fun observeAll(): Flow<List<ReminderStyle>> =
        dao.observeAll().map { rows -> builtIns + rows.map { it.toDomain() } }

    override suspend fun get(id: String): ReminderStyle? = withContext(Dispatchers.IO) {
        if (id.startsWith(BUILT_IN_PREFIX)) {
            builtIns.firstOrNull { it.id == id }
        } else {
            dao.get(id)?.toDomain()
        }
    }

    override suspend fun save(style: ReminderStyle): ReminderStyle = withContext(Dispatchers.IO) {
        require(style.origin == ReminderStyleOrigin.CUSTOM) { "内置样式不能修改" }
        require(!style.id.startsWith(BUILT_IN_PREFIX) && style.id.isNotBlank()) { "自定义样式 ID 无效" }
        val now = System.currentTimeMillis()
        val existing = dao.get(style.id)
        val saved = style.copy(
            name = style.name.trim().ifBlank { "自定义样式" },
            description = style.description.trim(),
            overlayAlpha = style.overlayAlpha.coerceIn(0f, 0.85f),
            blurRadiusDp = style.blurRadiusDp.coerceIn(0f, 30f),
            createdAt = existing?.createdAt ?: style.createdAt.takeIf { it > 0L } ?: now,
            updatedAt = now,
        )
        dao.upsert(saved.toEntity())
        saved
    }

    override suspend fun delete(id: String): Unit = withContext(Dispatchers.IO) {
        if (id.startsWith(BUILT_IN_PREFIX)) return@withContext
        dao.delete(id)
        runCatching {
            val root = File(context.filesDir, "reminder_styles").canonicalFile
            val dir = File(root, id).canonicalFile
            if (dir.path.startsWith(root.path + File.separator)) {
                dir.deleteRecursively()
            }
        }
        Unit
    }

    private fun ReminderStyleEntity.toDomain(): ReminderStyle = ReminderStyle(
        id = id,
        name = name,
        description = description,
        origin = ReminderStyleOrigin.CUSTOM,
        category = enumOrNull<ReminderStyleCategory>(category) ?: ReminderStyleCategory.CUSTOM_IMAGE,
        backgroundType = enumOrNull<ReminderBackgroundType>(backgroundType)
            ?: ReminderBackgroundType.IMAGE,
        builtInStyle = builtInStyle?.let { enumOrNull<AlarmVisualStyle>(it) },
        mediaPath = mediaPath?.takeIf { it.isNotBlank() },
        imagePaths = imagePaths.split('\n').filter { it.isNotBlank() },
        webUrl = webUrl?.takeIf { it.isNotBlank() },
        sourceUrl = sourceUrl?.takeIf { it.isNotBlank() },
        scaleMode = enumOrNull<BackgroundScaleMode>(scaleMode) ?: BackgroundScaleMode.COVER,
        muted = muted,
        loop = loop,
        overlayAlpha = overlayAlpha,
        blurRadiusDp = blurRadiusDp,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun ReminderStyle.toEntity(): ReminderStyleEntity = ReminderStyleEntity(
        id = id,
        name = name,
        description = description,
        category = category.name,
        backgroundType = backgroundType.name,
        builtInStyle = builtInStyle?.name,
        mediaPath = mediaPath,
        imagePaths = imagePaths.joinToString("\n"),
        webUrl = webUrl,
        sourceUrl = sourceUrl,
        scaleMode = scaleMode.name,
        muted = muted,
        loop = loop,
        overlayAlpha = overlayAlpha,
        blurRadiusDp = blurRadiusDp,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private inline fun <reified T : Enum<T>> enumOrNull(value: String): T? =
        runCatching { enumValueOf<T>(value) }.getOrNull()

    private companion object {
        const val BUILT_IN_PREFIX = "builtin:"
    }
}
