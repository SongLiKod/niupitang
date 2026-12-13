package com.niupitang.core.common

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VoiceWakePhraseTest {

    @Test
    fun `wake word at beginning is detected`() {
        assertTrue(VoiceWakePhrase.containsWakeWord("牛皮糖"))
        assertTrue(VoiceWakePhrase.containsWakeWord("牛皮糖，明天早上八点提醒我交房租"))
        assertTrue(VoiceWakePhrase.containsWakeWord("小牛皮糖下午三点开会"))
    }

    @Test
    fun `wake word in the middle does not trigger`() {
        assertFalse(VoiceWakePhrase.containsWakeWord("我想买牛皮糖"))
        assertFalse(VoiceWakePhrase.containsWakeWord("今天吃牛皮糖吗"))
    }

    @Test
    fun `command after wake word is extracted`() {
        assertEquals(
            "明天早上八点提醒我交房租",
            VoiceWakePhrase.commandAfterWakeWord("牛皮糖，明天早上八点提醒我交房租。"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("牛皮糖 打开微信"),
        )
    }

    @Test
    fun `leading fillers and punctuation are ignored`() {
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("嗯，那个，牛皮糖，打开微信"),
        )
        assertEquals(
            "打开微信",
            VoiceWakePhrase.commandAfterWakeWord("你好牛皮糖 打开微信"),
        )
    }

    @Test
    fun `wake only phrases produce empty command`() {
        assertEquals("", VoiceWakePhrase.commandAfterWakeWord("牛皮糖"))
        assertEquals("", VoiceWakePhrase.commandAfterWakeWord("牛皮糖在吗"))
        assertEquals("", VoiceWakePhrase.commandAfterWakeWord("牛皮糖，你好呀"))
    }

    @Test
    fun `small wake word keeps the command`() {
        assertEquals(
            "下午三点开会",
            VoiceWakePhrase.commandAfterWakeWord("小牛皮糖，下午三点开会"),
        )
    }
}
