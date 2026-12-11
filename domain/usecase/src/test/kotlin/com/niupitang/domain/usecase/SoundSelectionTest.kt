package com.niupitang.domain.usecase

import com.niupitang.domain.model.SoundSelection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SoundSelectionTest {

    @Test
    fun `task override wins over global`() {
        val taskSound = SoundSelection.builtIn("stuck")
        assertEquals(taskSound, SoundSelection.effective(taskSound, "content://global"))
    }

    @Test
    fun `null task sound follows global`() {
        val global = SoundSelection.builtIn("clock_in")
        assertEquals(global, SoundSelection.effective(null, global))
    }

    @Test
    fun `explicit system default falls back to platform default`() {
        assertNull(SoundSelection.effective(SoundSelection.SYSTEM_DEFAULT, SoundSelection.builtIn("clock_in")))
    }

    @Test
    fun `blank override follows global`() {
        assertEquals("content://global", SoundSelection.effective("  ", "content://global"))
    }

    @Test
    fun `built in id parsing ignores other schemes`() {
        assertNull(SoundSelection.builtInId("content://alarm"))
        assertEquals("l4_stuck", SoundSelection.builtInId(SoundSelection.builtIn("l4_stuck")))
    }
}
