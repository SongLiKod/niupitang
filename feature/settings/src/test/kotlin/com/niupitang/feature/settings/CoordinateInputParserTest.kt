package com.niupitang.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoordinateInputParserTest {

    @Test
    fun `parses longitude first pair from giskit`() {
        val pair = parseCoordinatePair("106.824829, 28.132972")
        assertEquals("28.132972", pair?.latText)
        assertEquals("106.824829", pair?.lngText)
    }

    @Test
    fun `parses latitude first pair when second value can only be longitude`() {
        val pair = parseCoordinatePair("28.132972 106.824829")
        assertEquals("28.132972", pair?.latText)
        assertEquals("106.824829", pair?.lngText)
    }

    @Test
    fun `parses chinese comma and brackets`() {
        val pair = parseCoordinatePair("（106.824829，28.132972）")
        assertEquals("28.132972", pair?.latText)
        assertEquals("106.824829", pair?.lngText)
    }

    @Test
    fun `defaults to longitude first when both values fit latitude range`() {
        val pair = parseCoordinatePair("30.5728, 28.1329")
        assertEquals("28.1329", pair?.latText)
        assertEquals("30.5728", pair?.lngText)
    }

    @Test
    fun `supports negative coordinates`() {
        val pair = parseCoordinatePair("-122.4194,-37.7749")
        assertEquals("-37.7749", pair?.latText)
        assertEquals("-122.4194", pair?.lngText)
    }

    @Test
    fun `single value is left to normal field input`() {
        assertNull(parseCoordinatePair("106.824829"))
        assertNull(parseCoordinatePair("28.132972"))
    }

    @Test
    fun `rejects three numbers and out of range values`() {
        assertNull(parseCoordinatePair("106.824829, 28.132972, 10"))
        assertNull(parseCoordinatePair("190.0, 28.1"))
        assertNull(parseCoordinatePair("106.8, 95.2"))
        assertNull(parseCoordinatePair("abc, 28.1"))
    }
}
