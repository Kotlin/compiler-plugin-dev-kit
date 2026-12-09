package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.deleteIfExists
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeduplicatedJarTest {
    private val plugin = "META-INF/kotlin/plugin/my.plugin"

    private val plainFiles =
        mapOf(
            "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n".toByteArray(),
            "my/plugin/DevKitEntryPoint.class" to byteArrayOf(1, 2, 3),
            "$plugin/entryPoint/Runtime.class" to byteArrayOf(4, 5, 6),
        )

    private val sharedFiles =
        mapOf(
            "$plugin/versions/2.3.0/Plugin.class" to ByteArray(5000) { (it % 7).toByte() },
            "$plugin/versions/2.4.0/Plugin.class" to ByteArray(5000) { (it % 7).toByte() },
            "$plugin/versions/2.4.0/Other.class" to ByteArray(5000) { (it % 11).toByte() },
            "$plugin/versions/2.4.0/empty.txt" to ByteArray(0),
        )

    @Test
    fun `stores each distinct file of the plugin directory one time`() {
        val jar = jar(plainFiles + sharedFiles)
        DeduplicatedJar.rewrite(jar, deduplicate = true)

        val files = files(jar)
        assertEquals(
            plainFiles.keys +
                setOf("$plugin/index", "$plugin/blobs/0", "$plugin/blobs/1", "$plugin/blobs/2"),
            files.keys,
        )
        assertEquals("META-INF/MANIFEST.MF", files.keys.first())
        assertEquals(
            """
            devkit-index-1
            0	versions/2.3.0/Plugin.class
            1	versions/2.4.0/Other.class
            0	versions/2.4.0/Plugin.class
            2	versions/2.4.0/empty.txt

            """
                .trimIndent(),
            files.getValue("$plugin/index").decodeToString(),
        )
        assertContentEquals(
            sharedFiles["$plugin/versions/2.4.0/Plugin.class"],
            files["$plugin/blobs/0"],
        )
    }

    @Test
    fun `expands a deduplicated jar to the files of the original jar`() {
        val jar = jar(plainFiles + sharedFiles)
        assertNull(DeduplicatedJar.expandToTemporaryJar(jar.toPath()))
        DeduplicatedJar.rewrite(jar, deduplicate = true)

        val expanded = DeduplicatedJar.expandToTemporaryJar(jar.toPath())!!
        assertFilesEqual(plainFiles + sharedFiles, files(expanded.toFile()))
        expanded.deleteIfExists()
    }

    @Test
    fun `gives the files of an embedded dependency a blob of the jar`() {
        val dependencyFiles =
            mapOf(
                "META-INF/kotlin/plugin/lib/versions/2.3.0/Lib.class" to byteArrayOf(7),
                "META-INF/kotlin/plugin/lib/versions/2.4.0/Lib.class" to byteArrayOf(7),
            )
        val dependency = jar(dependencyFiles)
        DeduplicatedJar.rewrite(dependency, deduplicate = true)
        val root = "$plugin/dependencies/zip_1"
        val embedded = files(dependency).mapKeys { "$root/${it.key}" }
        val expected = plainFiles + sharedFiles + dependencyFiles.mapKeys { "$root/${it.key}" }

        val jar = jar(plainFiles + sharedFiles + embedded)
        DeduplicatedJar.rewrite(jar, deduplicate = true)
        assertEquals(
            plainFiles.keys + "$plugin/index" + (0..3).map { "$plugin/blobs/$it" },
            files(jar).keys,
        )
        val expanded = DeduplicatedJar.expandToTemporaryJar(jar.toPath())!!
        assertFilesEqual(expected, files(expanded.toFile()))
        expanded.deleteIfExists()

        val plain = jar(plainFiles + sharedFiles + embedded)
        DeduplicatedJar.rewrite(plain, deduplicate = false)
        assertFilesEqual(expected, files(plain))
    }

    @Test
    fun `leaves a jar with no plugin directory unchanged`() {
        val jar = jar(plainFiles.filterKeys { !it.startsWith(plugin) })
        DeduplicatedJar.rewrite(jar, deduplicate = true)

        assertFilesEqual(plainFiles.filterKeys { !it.startsWith(plugin) }, files(jar))
    }

    private fun assertFilesEqual(expected: Map<String, ByteArray>, actual: Map<String, ByteArray>) {
        assertEquals(expected.keys, actual.keys)
        for ((name, content) in expected) assertContentEquals(content, actual[name], name)
    }

    private fun files(jar: File): Map<String, ByteArray> =
        ZipFile(jar).use { zip ->
            zip.entries()
                .asSequence()
                .filter { !it.isDirectory }
                .associate {
                    it.name to zip.getInputStream(it).readBytes()
                }
        }

    private fun jar(files: Map<String, ByteArray>): File {
        val jar = File.createTempFile("deduplicated-jar-test", ".jar").apply { deleteOnExit() }
        ZipOutputStream(jar.outputStream()).use { zip ->
            for ((name, content) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return jar
    }
}
