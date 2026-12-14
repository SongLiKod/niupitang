package com.niupitang.domain.usecase

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VoiceConfirmationParserTest {

    @Test
    fun `confirm words are recognized`() {
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("确定"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("确认设置"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("好的，设置吧"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("可以"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("就这样"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("嗯"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("OK"))
        assertEquals(VoiceConfirmation.CONFIRM, VoiceConfirmationParser.parse("我确定"))
    }

    @Test
    fun `retry words are recognized`() {
        assertEquals(VoiceConfirmation.RETRY, VoiceConfirmationParser.parse("重新说"))
        assertEquals(VoiceConfirmation.RETRY, VoiceConfirmationParser.parse("重新听一次"))
        assertEquals(VoiceConfirmation.RETRY, VoiceConfirmationParser.parse("再说一遍"))
        assertEquals(VoiceConfirmation.RETRY, VoiceConfirmationParser.parse("不对，重来"))
        assertEquals(VoiceConfirmation.RETRY, VoiceConfirmationParser.parse("不确定"))
        assertEquals(VoiceConfirmation.RETRY, VoiceConfirmationParser.parse("不行"))
    }

    @Test
    fun `cancel words are recognized`() {
        assertEquals(VoiceConfirmation.CANCEL, VoiceConfirmationParser.parse("取消"))
        assertEquals(VoiceConfirmation.CANCEL, VoiceConfirmationParser.parse("算了"))
        assertEquals(VoiceConfirmation.CANCEL, VoiceConfirmationParser.parse("不用了"))
        assertEquals(VoiceConfirmation.CANCEL, VoiceConfirmationParser.parse("先不设置"))
    }

    @Test
    fun `edit words are recognized`() {
        assertEquals(VoiceConfirmation.EDIT, VoiceConfirmationParser.parse("修改"))
        assertEquals(VoiceConfirmation.EDIT, VoiceConfirmationParser.parse("编辑一下"))
    }

    @Test
    fun `long task sentence is not mistaken for confirmation`() {
        assertEquals(
            VoiceConfirmation.UNKNOWN,
            VoiceConfirmationParser.parse("我确定明天下午三点提醒我交房租"),
        )
        assertEquals(
            VoiceConfirmation.UNKNOWN,
            VoiceConfirmationParser.parse("可以明天下午三点提醒我交房租"),
        )
        assertEquals(
            VoiceConfirmation.UNKNOWN,
            VoiceConfirmationParser.parse("好，明天下午三点提醒我交房租"),
        )
    }

    @Test
    fun `unrelated answer is unknown`() {
        assertEquals(VoiceConfirmation.UNKNOWN, VoiceConfirmationParser.parse("明天下午三点"))
        assertEquals(VoiceConfirmation.UNKNOWN, VoiceConfirmationParser.parse(""))
    }

    @Test
    fun `cancel command is only recognized for short cancel-only answers`() {
        assertTrue(VoiceConfirmationParser.isCancelCommand("取消"))
        assertTrue(VoiceConfirmationParser.isCancelCommand("算了"))
        assertFalse(VoiceConfirmationParser.isCancelCommand("取消订票"))
        assertFalse(VoiceConfirmationParser.isCancelCommand("明天取消会议"))
    }
}
