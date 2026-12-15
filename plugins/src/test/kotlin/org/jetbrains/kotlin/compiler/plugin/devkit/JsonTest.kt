package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class JsonTest {
    @Test
    fun `parses nested documents`() {
        val document =
            parseJson(
                """
                {
                  "IIU": [
                    {"build": "263.8311.190", "size": 1234567890, "ok": true, "none": null}
                  ],
                  "list": [1, 2.5, "three"],
                  "empty": {}
                }
                """
                    .trimIndent(),
            )

        val releases = document["IIU"].asArrayOrNull().orEmpty()
        assertEquals("263.8311.190", releases.single()["build"].asStringOrNull())
        assertEquals(1234567890L, releases.single()["size"])
        assertEquals(true, releases.single()["ok"])
        assertNull(releases.single()["none"])
        assertEquals(listOf(1L, 2.5, "three"), document["list"])
        assertEquals(emptyMap<String, Any?>(), document["empty"])
    }

    @Test
    fun `parses escapes`() {
        assertEquals("a/b\"c\\d\ne", parseJson("\"a\\/b\\\"c\\\\d\\ne\""))
        assertEquals("é", parseJson("\"\\u00e9\""))
    }

    @Test
    fun `reads the members of anything`() {
        assertNull(parseJson("null")["missing"])
        assertNull(parseJson("[1, 2]")["missing"])
        assertNull(parseJson("null").asArrayOrNull())
        assertNull(parseJson("1").asStringOrNull())
    }

    @Test
    fun `rejects malformed documents`() {
        assertFailsWith<Exception> { parseJson("") }
        assertFailsWith<Exception> { parseJson("{\"a\": 1} trailing") }
        assertFailsWith<Exception> { parseJson("[1, 2") }
        assertFailsWith<Exception> { parseJson("nul") }
        assertFailsWith<Exception> { parseJson("\"unterminated") }
    }
}
