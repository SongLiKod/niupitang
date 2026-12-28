package com.niupitang.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReminderStyleModelsTest {

    @Test
    fun `built-in catalog covers every visual style with unique ids`() {
        val styles = builtInReminderStyles()
        assertEquals(AlarmVisualStyle.entries.size, styles.size)
        assertEquals(styles.size, styles.map { it.id }.distinct().size)
        assertTrue(styles.all { it.isBuiltIn })
        assertTrue(styles.all { !it.editable && !it.deletable })
        assertNotNull(styles.firstOrNull { it.category == ReminderStyleCategory.ZODIAC_SUGAR })
        assertNotNull(styles.firstOrNull { it.category == ReminderStyleCategory.LUCKY_WORD })
        assertNotNull(styles.firstOrNull { it.category == ReminderStyleCategory.SUGAR_ANIMATION })
    }

    @Test
    fun `selection falls back to built-in when custom style is missing`() {
        val styles = builtInReminderStyles()
        val settings = AppSettings(
            alarmVisualStyle = AlarmVisualStyle.CARAMEL_MELT,
            selectedReminderStyleId = "custom_missing",
        )
        val resolved = resolveSelectedReminderStyle(styles, settings)
        assertTrue(resolved.isBuiltIn)
        assertEquals(AlarmVisualStyle.CARAMEL_MELT, resolved.builtInStyle)
    }

    @Test
    fun `selection keeps existing custom style`() {
        val custom = ReminderStyle(
            id = "custom_demo",
            name = "我的图片",
            origin = ReminderStyleOrigin.CUSTOM,
            category = ReminderStyleCategory.CUSTOM_IMAGE,
            backgroundType = ReminderBackgroundType.IMAGE,
            mediaPath = "/tmp/image",
        )
        val settings = AppSettings(selectedReminderStyleId = custom.id)
        val resolved = resolveSelectedReminderStyle(builtInReminderStyles() + custom, settings)
        assertEquals(custom.id, resolved.id)
        assertFalse(resolved.isBuiltIn)
        assertTrue(resolved.editable && resolved.deletable)
    }
}

class TaskReminderStyleResolutionTest {

    private val customImage = ReminderStyle(
        id = "custom_cat",
        name = "猫咪图片",
        origin = ReminderStyleOrigin.CUSTOM,
        category = ReminderStyleCategory.CUSTOM_IMAGE,
        backgroundType = ReminderBackgroundType.IMAGE,
        mediaPath = "/tmp/cat.jpg",
    )

    private fun task(
        id: Long = 42L,
        mode: TaskFullscreenStyleMode = TaskFullscreenStyleMode.DEFAULT,
        styleId: String? = null,
        category: ReminderStyleCategory? = null,
    ) = Task(
        id = id,
        title = "测试任务",
        fullscreenStyleMode = mode,
        fullscreenStyleId = styleId,
        fullscreenRandomCategory = category,
        lastFireAt = java.time.Instant.ofEpochMilli(1_700_000_000_000L),
    )

    @Test
    fun `task default style follows selected global style even when custom exists`() {
        val styles = builtInReminderStyles() + customImage
        val settings = AppSettings(
            alarmVisualStyle = AlarmVisualStyle.CARAMEL_MELT,
            selectedReminderStyleId = customImage.id,
        )
        val resolved = resolveTaskReminderStyle(task(), styles, settings, attempt = 2)
        assertEquals(customImage.id, resolved.id)
    }

    @Test
    fun `task specific style wins and missing style falls back to global`() {
        val styles = builtInReminderStyles() + customImage
        val settings = AppSettings(alarmVisualStyle = AlarmVisualStyle.FROST_CLOCK)
        val specific = resolveTaskReminderStyle(
            task(mode = TaskFullscreenStyleMode.SPECIFIC, styleId = customImage.id),
            styles = styles,
            settings = settings,
        )
        assertEquals(customImage.id, specific.id)

        val missing = resolveTaskReminderStyle(
            task(mode = TaskFullscreenStyleMode.SPECIFIC, styleId = "custom_gone"),
            styles = styles,
            settings = settings,
        )
        assertEquals(AlarmVisualStyle.FROST_CLOCK, missing.builtInStyle)
    }

    @Test
    fun `task random picks within chosen category and is stable for same firing`() {
        val styles = builtInReminderStyles() + customImage
        val settings = AppSettings()
        val task = task(
            mode = TaskFullscreenStyleMode.RANDOM,
            category = ReminderStyleCategory.ZODIAC_SUGAR,
        )
        val first = resolveTaskReminderStyle(task, styles, settings, attempt = 1)
        val second = resolveTaskReminderStyle(task, styles, settings, attempt = 1)
        assertEquals(first.id, second.id)
        assertEquals(ReminderStyleCategory.ZODIAC_SUGAR, first.category)
    }

    @Test
    fun `task random without category uses all styles`() {
        val styles = builtInReminderStyles() + customImage
        val settings = AppSettings()
        val task = task(mode = TaskFullscreenStyleMode.RANDOM, category = null)
        val first = resolveTaskReminderStyle(task, styles, settings, attempt = 1)
        assertTrue(first.id in styles.map { it.id })
        val second = resolveTaskReminderStyle(task, styles, settings, attempt = 2)
        assertTrue(second.id in styles.map { it.id })
    }

    @Test
    fun `task random empty category falls back to all styles`() {
        val styles = builtInReminderStyles()
        val settings = AppSettings()
        val task = task(
            mode = TaskFullscreenStyleMode.RANDOM,
            category = ReminderStyleCategory.CUSTOM_WEB,
        )
        val resolved = resolveTaskReminderStyle(task, styles, settings, attempt = 1)
        assertTrue(resolved.id in styles.map { it.id })
    }
}
