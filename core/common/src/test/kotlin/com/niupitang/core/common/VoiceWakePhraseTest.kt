package com.niupitang.core.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VoiceWakePhraseTest {

    private val defaultPhrase = VoiceWakeContract.DEFAULT_WAKE_PHRASE

    @Test
    fun `default phrase at beginning is detected`() {
        assertTrue(VoiceWakePhrase.containsWakeWord("小唐小唐"))
        assertTrue(VoiceWakePhrase.containsWakeWord("小唐小唐，明天早上八点提醒我交房租"))
        assertTrue(VoiceWakePhrase.containsWakeWord("小唐，小唐 打开微信"))
    }

    @Test
    fun `default phrase tolerates common speech recognition homophones`() {
        assertTrue(VoiceWakePhrase.containsWakeWord("小糖小糖"))
        assertTrue(VoiceWakePhrase.containsWakeWord("小唐小糖，打开微信"))
        assertTrue(VoiceWakePhrase.containsWakeWord("小汤小汤，下午三点开会"))
        assertTrue(VoiceWakePhrase.containsWakeWord("小糖糖"))
    }

    @Test
    fun `single half does not trigger the double default`() {
        assertFalse(VoiceWakePhrase.containsWakeWord("小唐"))
        assertFalse(VoiceWakePhrase.containsWakeWord("小糖"))
        assertFalse(VoiceWakePhrase.containsWakeWord("小唐下午三点开会"))
    }

    @Test
    fun `phrase in the middle does not trigger`() {
        assertFalse(VoiceWakePhrase.containsWakeWord("我想买小唐小唐"))
        assertFalse(VoiceWakePhrase.containsWakeWord("今天小糖小糖吗"))
    }

    @Test
    fun `command after wake word is extracted`() {
        assertEquals(
            "明天早上八点提醒我交房租",
            VoiceWakePhrase.commandAfterWakeWord("小唐小唐，明天早上八点提醒我交房租。"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("小唐，小唐 打开微信"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("小唐小唐打开微信"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("小唐小唐呀，打开微信"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("小糖小糖，打开微信"),
        )
    }

    @Test
    fun `leading fillers and punctuation are ignored`() {
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("嗯，那个，小唐小唐，打开微信"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("你好小唐小唐 打开微信"),
        )
    }

    @Test
    fun `wake only phrases produce empty command`() {
        assertEquals("", VoiceWakePhrase.commandAfterWakeWord("小唐小唐"))
        assertEquals("", VoiceWakePhrase.commandAfterWakeWord("小唐小唐在吗"))
        assertEquals("", VoiceWakePhrase.commandAfterWakeWord("小唐小唐，你好呀"))
    }

    @Test
    fun `custom phrase is matched instead of the default`() {
        val custom = "小糖豆"
        assertTrue(VoiceWakePhrase.containsWakeWord("小糖豆，下午三点开会", custom))
        assertFalse(VoiceWakePhrase.containsWakeWord("小唐小唐，下午三点开会", custom))
        assertEquals(
            "下午三点开会",
            VoiceWakePhrase.commandAfterWakeWord("小糖豆，下午三点开会", custom),
        )
        assertTrue(VoiceWakePhrase.containsWakeWord("你好小糖豆，下午三点开会", "你好小糖豆"))
    }

    @Test
    fun `phrase validation normalizes spaces and punctuation`() {
        assertEquals("小糖豆", VoiceWakePhrase.normalizePhrase(" 小糖，豆。"))
        assertTrue(VoiceWakePhrase.isValidPhrase(" 小糖，豆。"))
        assertFalse(VoiceWakePhrase.isValidPhrase("糖"))
        assertFalse(VoiceWakePhrase.isValidPhrase("，。！"))
        assertFalse(VoiceWakePhrase.isValidPhrase("一二三四五六七八九十一二三四"))
        assertFalse(VoiceWakePhrase.containsWakeWord("小糖豆", "，。！"))
        assertTrue(VoiceWakePhrase.looksRepeated(defaultPhrase))
        assertFalse(VoiceWakePhrase.looksRepeated("小糖豆"))
    }
}
