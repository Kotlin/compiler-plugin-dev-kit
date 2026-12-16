package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PropertiesTest {
    @Test
    fun `true means a single bootstrap build`() {
        assertEquals(1, parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "true"))
    }

    @Test
    fun `a number is the count itself`() {
        assertEquals(10, parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "10"))
        assertEquals(2, parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "2"))
    }

    @Test
    fun `a count of zero or less passes through for useLatestBootstrap to reject`() {
        assertEquals(0, parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "0"))
        assertEquals(-1, parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "-1"))
    }

    @Test
    fun `false, an absent, and a blank value mean no bootstrap build`() {
        assertNull(parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "false"))
        assertNull(parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, null))
        assertNull(parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, ""))
        assertNull(parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, "  "))
    }

    @Test
    fun `any other value is an error naming the property and the value`() {
        for (value in listOf("yesterday", "True", "TRUE", "FALSE", "10x")) {
            val error =
                assertFailsWith<IllegalStateException> {
                    parseBooleanOrNumber(USE_LATEST_BOOTSTRAP_PROPERTY, value)
                }
            assertEquals(
                "$USE_LATEST_BOOTSTRAP_PROPERTY must be true, false, or a number, but is '$value'",
                error.message,
            )
        }
    }
}
