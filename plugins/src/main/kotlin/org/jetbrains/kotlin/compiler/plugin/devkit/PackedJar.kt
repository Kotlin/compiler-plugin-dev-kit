package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import org.gradle.api.Action
import org.gradle.api.Task
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.bundling.Jar
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.PACKED_PAYLOAD_NAME
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.PLUGIN_PATH
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.VERSIONS_PATH
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.LZMAInputStream
import org.tukaani.xz.LZMAOutputStream

/**
 * Reads and writes the packed form of a multi-version jar.
 *
 * In a packed jar, one stored entry, the payload, replaces every file below [PLUGIN_PATH]. The
 * payload is an LZMA stream of an index and of each distinct file content, so the payload holds a
 * class that many versions share only one time. `docs/spec.md` describes the format.
 *
 * A compiler plugin jar has its own reader, `DevKitPackedReader.template.kt`. Change the format in
 * both files.
 */
internal object PackedJar {
    private const val MAGIC = 0x444B5031

    private val payloadPattern = Regex("(.*/|)$PLUGIN_PATH/[^/]+/$PACKED_PAYLOAD_NAME")

    private val versionPattern = Regex("/$VERSIONS_PATH/([^/]+)/")

    private class Entry(val name: String, val time: Long, val content: ByteArray?) {
        val isDirectory: Boolean
            get() = content == null
    }

    /**
     * Rewrites [jar]. The payload of an embedded dependency becomes plain files first, so the
     * payload of the result doesn't hold another payload.
     *
     * @param pack when false, the result has plain entries only.
     */
    fun rewrite(jar: File, pack: Boolean) {
        val (entries, hadPayload) = readExpanded(jar)
        if (!pack && !hadPayload) return
        val output = Files.createTempFile(jar.parentFile.toPath(), jar.name, ".tmp")
        try {
            write(output, entries, pack)
            Files.move(output, jar.toPath(), REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(output)
        }
    }

    /**
     * Writes the plain form of [jar] to a temporary jar.
     *
     * @return the temporary jar, or null when [jar] has no payload. The caller deletes the jar.
     */
    fun expandToTemporaryJar(jar: Path): Path? {
        if (!jar.isRegularFile() || jar.extension != "jar") return null
        val hasPayload =
            ZipFile(jar.toFile()).use { zip ->
                zip.entries().asSequence().any { payloadPattern.matches(it.name) }
            }
        if (!hasPayload) return null
        val output = Files.createTempFile("devkit-expanded", ".jar")
        write(output, readExpanded(jar.toFile()).first, pack = false)
        return output
    }

    private fun readExpanded(jar: File): Pair<List<Entry>, Boolean> {
        val entries = mutableListOf<Entry>()
        var hadPayload = false
        ZipFile(jar).use { zip ->
            for (zipEntry in zip.entries()) {
                if (zipEntry.isDirectory) {
                    entries += Entry(zipEntry.name, zipEntry.time, null)
                    continue
                }
                val content = zip.getInputStream(zipEntry).use { it.readBytes() }
                val payload = payloadPattern.matchEntire(zipEntry.name)
                if (payload == null) {
                    entries += Entry(zipEntry.name, zipEntry.time, content)
                } else {
                    hadPayload = true
                    val root = payload.groupValues[1]
                    decode(content).mapTo(entries) { (name, bytes) ->
                        Entry(root + name, zipEntry.time, bytes)
                    }
                }
            }
        }
        return entries to hadPayload
    }

    private fun write(output: Path, entries: List<Entry>, pack: Boolean) {
        val pluginId =
            entries
                .filter { !it.isDirectory && it.name.startsWith("$PLUGIN_PATH/") }
                .mapTo(mutableSetOf()) {
                    it.name.removePrefix("$PLUGIN_PATH/").substringBefore('/')
                }
                .singleOrNull()
                ?.takeIf { pack }
        val packed =
            if (pluginId == null) emptyList()
            else entries.filter { !it.isDirectory && it.name.startsWith("$PLUGIN_PATH/") }
        ZipOutputStream(Files.newOutputStream(output)).use { zip ->
            zip.setLevel(Deflater.BEST_COMPRESSION)
            for (entry in entries) {
                if (pluginId != null && entry.name.startsWith("$PLUGIN_PATH/")) continue
                zip.putNextEntry(
                    ZipEntry(entry.name).apply { if (entry.time >= 0) time = entry.time },
                )
                entry.content?.let(zip::write)
                zip.closeEntry()
            }
            if (packed.isNotEmpty()) {
                val payload = encode(packed)
                zip.putNextEntry(
                    ZipEntry("$PLUGIN_PATH/$pluginId/$PACKED_PAYLOAD_NAME").apply {
                        packed.first().time.takeIf { it >= 0 }?.let { time = it }
                        // The payload is already compressed. A stored entry is also the cheapest
                        // one to read from a class loader.
                        method = ZipEntry.STORED
                        size = payload.size.toLong()
                        compressedSize = payload.size.toLong()
                        crc = CRC32().apply { update(payload) }.value
                    },
                )
                zip.write(payload)
                zip.closeEntry()
            }
        }
    }

    private fun encode(files: List<Entry>): ByteArray {
        // LZMA finds a repeated byte sequence only inside its dictionary, and a small distance
        // costs fewer bits. This order puts the variants of one class near each other, and puts
        // the newest version first.
        val ordered =
            files.sortedWith(
                compareBy<Entry, KotlinToolingVersion?>(nullsFirst(reverseOrder())) {
                        versionPattern.find(it.name)?.groupValues?.get(1)?.let { version ->
                            runCatching { KotlinToolingVersion(version) }.getOrNull()
                        }
                    }
                    .thenBy { it.name },
            )
        val blobs = LinkedHashMap<ByteBuffer, Int>()
        val index = ordered.map { blobs.getOrPut(ByteBuffer.wrap(it.content!!)) { blobs.size } }
        val raw = ByteArrayOutputStream()
        DataOutputStream(raw).run {
            writeInt(MAGIC)
            writeInt(blobs.size)
            blobs.keys.forEach { writeInt(it.remaining()) }
            writeInt(ordered.size)
            ordered.forEachIndexed { i, entry ->
                writeUTF(entry.name)
                writeInt(index[i])
            }
            blobs.keys.forEach { write(it.array()) }
        }
        val options =
            LZMA2Options(LZMA2Options.PRESET_MAX).apply {
                // The decoder allocates the whole dictionary, so it is no larger than the data.
                dictSize =
                    raw.size().coerceIn(LZMA2Options.DICT_SIZE_MIN, LZMA2Options.DICT_SIZE_MAX)
                setLcLp(3, 0)
                pb = 0
                niceLen = LZMA2Options.NICE_LEN_MAX
            }
        val compressed = ByteArrayOutputStream()
        LZMAOutputStream(compressed, options, raw.size().toLong()).use { raw.writeTo(it) }
        return compressed.toByteArray()
    }

    private fun decode(payload: ByteArray): List<Pair<String, ByteArray>> =
        DataInputStream(LZMAInputStream(payload.inputStream())).use { data ->
            check(data.readInt() == MAGIC) { "Unknown format of the packed payload." }
            val sizes = IntArray(data.readInt()) { data.readInt() }
            val index = List(data.readInt()) { data.readUTF() to data.readInt() }
            val blobs = sizes.map { ByteArray(it).also(data::readFully) }
            index.map { (name, blob) -> name to blobs[blob] }
        }
}

/** Packs the archive of a [Jar] task after the task writes it. */
internal class PackJarAction(private val pack: Provider<Boolean>) : Action<Task> {
    override fun execute(task: Task) {
        PackedJar.rewrite((task as Jar).archiveFile.get().asFile, pack.get())
    }
}
