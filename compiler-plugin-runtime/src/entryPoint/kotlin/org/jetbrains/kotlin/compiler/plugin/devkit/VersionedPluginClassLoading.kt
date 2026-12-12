package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.ByteArrayInputStream
import java.io.InputStream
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
import java.util.function.Supplier
import kotlin.io.path.toPath
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.addOverlayAndDependencies
import org.jetbrains.kotlin.config.KotlinCompilerVersion
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

public object VersionedPluginClassLoading {
    private val cache = ConcurrentHashMap<String, ClassLoader>()

    /**
     * @param packedEntries gives the files of the packed payload of the plugin jar by their path in
     *   the jar, or null when the jar is plain.
     * @return a class loader that is also an [AutoCloseable]. Null when no version is compatible.
     */
    public fun resolve(
        anchor: Class<*>,
        id: String,
        packedEntries: Supplier<Map<String, ByteArray>?>,
    ): ClassLoader? {
        cache[id]?.let {
            return it
        }
        val parent = anchor.classLoader
        val currentVersion =
            KotlinCompilerVersion.getVersion()
                ?.let(::KotlinToolingVersion)
                ?.let(CompilerVersionAliases::map)
        val entries = packedEntries.get()
        if (entries != null) {
            currentVersion ?: return null
            val classpath = VersionResolution.resolvePacked(entries, id, currentVersion)
            classpath ?: return null
            return cache.getOrPut(id) {
                PackedPluginClassLoader(id, classpath, anchor.protectionDomain, parent.parent)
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
     * Defines the classes of a packed plugin from memory.
     *
     * @param classpath the files of the resolved classpath by their path in a classpath root.
     */
    private class PackedPluginClassLoader(
        val id: String,
        private val classpath: Map<String, ByteArray>,
        private val protectionDomain: ProtectionDomain?,
        parent: ClassLoader,
    ) : ClassLoader(parent), AutoCloseable {
        override fun findClass(name: String): Class<*> {
            val bytes =
                classpath[name.replace('.', '/') + ".class"] ?: throw ClassNotFoundException(name)
            return defineClass(name, bytes, 0, bytes.size, protectionDomain)
        }

        @Suppress("DEPRECATION") // The replacement, `URL.of`, needs JVM 20.
        override fun findResource(name: String): URL? =
            classpath[name]?.let { URL("devkit-packed", null, -1, "/$name", BytesHandler(it)) }

        override fun findResources(name: String): Enumeration<URL> =
            Collections.enumeration(listOfNotNull(findResource(name)))

        override fun close() {
            cache.remove(id, this)
        }
    }

    /** Opens [bytes] for the URL that holds this handler. A copy of the URL has no handler. */
    private class BytesHandler(private val bytes: ByteArray) : URLStreamHandler() {
        override fun openConnection(url: URL): URLConnection =
            object : URLConnection(url) {
                override fun connect() {}

                override fun getInputStream(): InputStream = ByteArrayInputStream(bytes)

                override fun getContentLength(): Int = bytes.size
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
