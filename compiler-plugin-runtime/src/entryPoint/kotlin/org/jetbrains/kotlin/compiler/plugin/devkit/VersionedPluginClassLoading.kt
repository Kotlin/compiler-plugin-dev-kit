package org.jetbrains.kotlin.compiler.plugin.devkit

import java.net.URI
import java.net.URL
import java.net.URLClassLoader
import java.net.URLConnection
import java.net.URLStreamHandler
import java.nio.file.Path
import java.security.ProtectionDomain
import java.util.Collections
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.toPath
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.INDEX_NAME
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.addOverlayAndDependencies
import org.jetbrains.kotlin.config.KotlinCompilerVersion
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

public object VersionedPluginClassLoading {
    private val cache = ConcurrentHashMap<String, ClassLoader>()

    /**
     * @return a class loader that is also an [AutoCloseable]. Null when no version is compatible.
     */
    public fun resolve(anchor: Class<*>, id: String): ClassLoader? {
        cache[id]?.let {
            return it
        }
        val parent = anchor.classLoader
        val currentVersion =
            KotlinCompilerVersion.getVersion()
                ?.let(::KotlinToolingVersion)
                ?.let(CompilerVersionAliases::map)
        val index = parent.getResourceAsStream("${VersionResolution.PLUGIN_PATH}/$id/$INDEX_NAME")
        if (index != null) {
            currentVersion ?: return null
            val files =
                VersionResolution.readIndex(id, index.use { it.readBytes() }.decodeToString())
            val classpath =
                VersionResolution.resolveDeduplicated(files, id, currentVersion) { blob ->
                    parent.getResourceAsStream(blob)?.use { it.readBytes() }
                        ?: error("The jar of plugin '$id' has no entry $blob")
                }
            classpath ?: return null
            return cache.getOrPut(id) {
                DeduplicatedPluginClassLoader(
                    id,
                    classpath,
                    parent,
                    anchor.protectionDomain,
                    parent.parent,
                )
            }
        }
        val urls =
            if (parent is URLClassLoader) parent.urLs.toList()
            else
                runCatching {
                    val method = parent.javaClass.getMethod("getUrls")
                    @Suppress("UNCHECKED_CAST")
                    method.invoke(parent) as? Iterable<URL>
                }
                    .getOrNull()
        if (currentVersion == null || urls == null) return null
        return cache.getOrPut(id) { resolveUncached(parent, id, urls, currentVersion) }
    }

    private fun resolveUncached(
        parent: ClassLoader,
        id: String,
        urls: Iterable<URL>,
        currentVersion: KotlinToolingVersion,
    ): URLClassLoader {
        val paths = buildList {
            urls.forEach { addOverlayAndDependencies(id, it.toURI().toPath(), currentVersion) }
        }
        val urls = paths.map {
            val url = it.toURL()
            // Disable caching for our directory-in-jar urls so hot reloading works
            if (url.protocol == "jar") url.withHandler(DisableCachesStreamHandler) else url
        }
        return PluginClassLoader(id, urls.toTypedArray(), parent.parent)
    }

    private class PluginClassLoader(val id: String, urls: Array<URL>, parent: ClassLoader) :
        URLClassLoader(urls, parent) {
        override fun close() {
            super.close()
            cache.remove(id, this)
        }
    }

    /**
     * Loads the classes of a deduplicated plugin.
     *
     * @param classpath the path of the blob of each file in the jar, by the path of the file in a
     *   classpath root.
     * @param jar the class loader that has the jar of the plugin. It reads a blob when the plugin
     *   first needs the file.
     */
    private class DeduplicatedPluginClassLoader(
        val id: String,
        private val classpath: Map<String, String>,
        private val jar: ClassLoader,
        private val protectionDomain: ProtectionDomain?,
        parent: ClassLoader,
    ) : ClassLoader(parent), AutoCloseable {
        override fun findClass(name: String): Class<*> {
            val bytes =
                classpath[name.replace('.', '/') + ".class"]?.let(jar::getResourceAsStream)?.use {
                    it.readBytes()
                } ?: throw ClassNotFoundException(name)
            return defineClass(name, bytes, 0, bytes.size, protectionDomain)
        }

        override fun findResource(name: String): URL? = classpath[name]?.let(jar::getResource)

        override fun findResources(name: String): Enumeration<URL> =
            Collections.enumeration(listOfNotNull(findResource(name)))

        override fun close() {
            cache.remove(id, this)
        }
    }

    private object DisableCachesStreamHandler : URLStreamHandler() {
        override fun openConnection(u: URL): URLConnection =
            u.withHandler(null).openConnection().apply { useCaches = false }
    }

    private fun Path.toURL(): URL = URI(toUri().toString() + "/").toURL()

    @Suppress("DEPRECATION") // deprecated on JVM 20+, but we need to support older JVMs
    private fun URL.withHandler(handler: URLStreamHandler?) = URL(null, toURI().toString(), handler)
}
