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
