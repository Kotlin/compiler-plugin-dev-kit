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
import kotlin.test.assertTrue

class PackedJarTest {
    private val plugin = "META-INF/kotlin/plugin/my.plugin"

    private val plainFiles =
        mapOf(
            "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n".toByteArray(),
            "my/plugin/DevKitEntryPoint.class" to byteArrayOf(1, 2, 3),
        )

    private val packedFiles =
        mapOf(
            "$plugin/versions/2.3.0/Plugin.class" to ByteArray(5000) { (it % 7).toByte() },
            "$plugin/versions/2.4.0/Plugin.class" to ByteArray(5000) { (it % 7).toByte() },
            "$plugin/versions/2.4.0/Other.class" to ByteArray(5000) { (it % 11).toByte() },
            "$plugin/versions/2.4.0/empty.txt" to ByteArray(0),
            "$plugin/entryPoint/Runtime.class" to byteArrayOf(4, 5, 6),
        )

    @Test
    fun `packs the plugin directory into one stored entry`() {
        val jar = jar(plainFiles + packedFiles)
        PackedJar.rewrite(jar, pack = true)

        ZipFile(jar).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            assertEquals(plainFiles.keys + "$plugin/packed.lzma", names.toSet())
            assertEquals("META-INF/MANIFEST.MF", names.first())
            assertEquals(ZipEntry.STORED, zip.getEntry("$plugin/packed.lzma").method)
        }
        assertFilesEqual(packedFiles, readPayload(jar, "$plugin/packed.lzma"))
    }

    @Test
    fun `expands a packed jar to the files of the original jar`() {
        val jar = jar(plainFiles + packedFiles)
        assertNull(PackedJar.expandToTemporaryJar(jar.toPath()))
        PackedJar.rewrite(jar, pack = true)

        val expanded = PackedJar.expandToTemporaryJar(jar.toPath())!!
        assertFilesEqual(plainFiles + packedFiles, files(expanded.toFile()))
        expanded.deleteIfExists()
    }

    @Test
    fun `moves the payload of an embedded dependency into the payload of the jar`() {
        val dependency =
            jar(mapOf("META-INF/kotlin/plugin/lib/versions/2.4.0/Lib.class" to byteArrayOf(7)))
        PackedJar.rewrite(dependency, pack = true)
        val root = "$plugin/dependencies/zip_1"
        val jar = jar(plainFiles + packedFiles + files(dependency).mapKeys { "$root/${it.key}" })
        val expected =
            packedFiles +
                ("$root/META-INF/kotlin/plugin/lib/versions/2.4.0/Lib.class" to byteArrayOf(7))

        PackedJar.rewrite(jar, pack = true)
        assertFilesEqual(expected, readPayload(jar, "$plugin/packed.lzma"))

        val plain = jar(plainFiles + packedFiles + files(dependency).mapKeys { "$root/${it.key}" })
        PackedJar.rewrite(plain, pack = false)
        assertFilesEqual(plainFiles + expected, files(plain))
    }

    @Test
    fun `leaves a jar with no plugin directory unpacked`() {
        val jar = jar(plainFiles)
        PackedJar.rewrite(jar, pack = true)

        assertFilesEqual(plainFiles, files(jar))
    }

    // The generated reader has its own LZMA decoder. Real class files give it long matches, far
    // distances, and repeated distances.
    @Test
    fun `the generated reader decodes the class files of a real jar`() {
        val stdlib = File(Unit::class.java.protectionDomain.codeSource.location.toURI())
        val classes = files(stdlib).filterKeys { it.endsWith(".class") }
        assertTrue(classes.size > 500, "${classes.size} classes in $stdlib")
        val versions =
            classes.mapKeys { "$plugin/versions/2.3.0/${it.key}" } +
                classes.entries.associate { (name, content) ->
                    // The second version differs from the first in one byte of every third class.
                    val changed = name.hashCode() % 3 == 0 && content.isNotEmpty()
                    "$plugin/versions/2.4.0/$name" to
                        if (changed) content.copyOf().also { it[it.size / 2]++ } else content
                }
        val jar = jar(plainFiles + versions)
        val plainSize = jar.length()

        PackedJar.rewrite(jar, pack = true)

        assertFilesEqual(versions, readPayload(jar, "$plugin/packed.lzma"))
        assertTrue(jar.length() < plainSize / 4, "${jar.length()} bytes of $plainSize")
    }

    private fun readPayload(jar: File, name: String): Map<String, ByteArray> =
        ZipFile(jar).use { zip ->
            zip.getInputStream(zip.getEntry(name)).use(DevKitPackedReader::read)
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
        val jar = File.createTempFile("packed-jar-test", ".jar").apply { deleteOnExit() }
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
