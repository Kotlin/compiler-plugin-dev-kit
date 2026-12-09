package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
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
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.BLOBS_PATH
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.ENTRY_POINT_PATH
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.INDEX_FORMAT
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.INDEX_NAME
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.PLUGIN_PATH

/**
 * Reads and writes the deduplicated form of a multi-version jar.
 *
 * In a deduplicated jar, the plugin directory has one entry for each distinct file content (a
 * blob), and an index that gives the blob of each file. So the jar holds a class that many versions
 * share only one time. The entry point runtime stays as plain files. `docs/spec.md` describes the
 * format.
 */
internal object DeduplicatedJar {
    private val indexPattern = Regex("(.*/|)$PLUGIN_PATH/([^/]+)/$INDEX_NAME")

    private class Entry(val name: String, val time: Long, val content: ByteArray?) {
        val isDirectory: Boolean
            get() = content == null
    }

    /**
     * Rewrites [jar]. The blobs of an embedded dependency become plain files first. So the result
     * has one index, and a file that the jar and a dependency share has one blob.
     *
     * @param deduplicate when false, the result has plain files only.
     */
    fun rewrite(jar: File, deduplicate: Boolean) {
        val (entries, hadIndex) = readExpanded(jar)
        if (!deduplicate && !hadIndex) return
        val output = Files.createTempFile(jar.parentFile.toPath(), jar.name, ".tmp")
        try {
            write(output, entries, deduplicate)
            Files.move(output, jar.toPath(), REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(output)
        }
    }

    /**
     * Writes the plain form of [jar] to a temporary jar.
     *
     * @return the temporary jar, or null when [jar] has no index. The caller deletes the jar.
     */
    fun expandToTemporaryJar(jar: Path): Path? {
        if (!jar.isRegularFile() || jar.extension != "jar") return null
        val hasIndex =
            ZipFile(jar.toFile()).use { zip ->
                zip.entries().asSequence().any { indexPattern.matches(it.name) }
            }
        if (!hasIndex) return null
        val output = Files.createTempFile("devkit-expanded", ".jar")
        write(output, readExpanded(jar.toFile()).first, deduplicate = false)
        return output
    }

    private fun readExpanded(jar: File): Pair<List<Entry>, Boolean> {
        val entries = mutableListOf<Entry>()
        ZipFile(jar).use { zip ->
            val indexes =
                zip.entries().asSequence().mapNotNull { indexPattern.matchEntire(it.name) }.toList()
            val blobDirs = indexes.map { "${it.value.removeSuffix(INDEX_NAME)}$BLOBS_PATH/" }
            for (zipEntry in zip.entries()) {
                val name = zipEntry.name
                if (blobDirs.any { name.startsWith(it) } || indexes.any { it.value == name })
                    continue
                val content = if (zipEntry.isDirectory) null else zip.read(zipEntry)
                entries += Entry(name, zipEntry.time, content)
            }
            for (index in indexes) {
                val (root, id) = index.destructured
                val time = zip.getEntry(index.value).time
                val files = VersionResolution.readIndex(id, zip.read(index.value).decodeToString())
                val blobs = HashMap<String, ByteArray>()
                files.mapTo(entries) { (path, blob) ->
                    Entry(root + path, time, blobs.getOrPut(blob) { zip.read(root + blob) })
                }
            }
            return entries to indexes.isNotEmpty()
        }
    }

    private fun ZipFile.read(name: String): ByteArray =
        read(getEntry(name) ?: error("${this.name} has no entry $name"))

    private fun ZipFile.read(entry: ZipEntry): ByteArray =
        getInputStream(entry).use { it.readBytes() }

    private fun write(output: Path, entries: List<Entry>, deduplicate: Boolean) {
        val pluginDir =
            entries
                .filter { !it.isDirectory && it.name.startsWith("$PLUGIN_PATH/") }
                .mapTo(mutableSetOf()) {
                    it.name.removePrefix("$PLUGIN_PATH/").substringBefore('/')
                }
                .singleOrNull()
                ?.takeIf { deduplicate }
                ?.let { "$PLUGIN_PATH/$it/" }
        fun isDeduplicated(entry: Entry) =
            pluginDir != null &&
                entry.name.startsWith(pluginDir) &&
                !entry.name.startsWith("$pluginDir$ENTRY_POINT_PATH/")

        ZipOutputStream(Files.newOutputStream(output)).use { zip ->
            zip.setLevel(Deflater.BEST_COMPRESSION)
            fun put(name: String, time: Long, content: ByteArray?) {
                zip.putNextEntry(ZipEntry(name).apply { if (time >= 0) this.time = time })
                content?.let(zip::write)
                zip.closeEntry()
            }
            for (entry in entries) {
                if (!isDeduplicated(entry)) put(entry.name, entry.time, entry.content)
            }
            val files =
                entries.filter { !it.isDirectory && isDeduplicated(it) }.sortedBy { it.name }
            if (pluginDir == null || files.isEmpty()) return
            val blobs = LinkedHashMap<ByteBuffer, Int>()
            val index = StringBuilder(INDEX_FORMAT).append('\n')
            for (file in files) {
                val blob = blobs.getOrPut(ByteBuffer.wrap(file.content!!)) { blobs.size }
                index
                    .append(blob)
                    .append('\t')
                    .append(file.name.removePrefix(pluginDir))
                    .append('\n')
            }
            val time = files.first().time
            put("$pluginDir$INDEX_NAME", time, index.toString().toByteArray())
            for ((content, blob) in blobs) put("$pluginDir$BLOBS_PATH/$blob", time, content.array())
        }
    }
}

/** Deduplicates the archive of a [Jar] task after the task writes it. */
internal class DeduplicateJarAction(private val deduplicate: Provider<Boolean>) : Action<Task> {
    override fun execute(task: Task) {
        DeduplicatedJar.rewrite((task as Jar).archiveFile.get().asFile, deduplicate.get())
    }
}
