package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.Closeable
import java.net.URL
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.invariantSeparatorsPathString
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.addOverlayAndDependencies
import org.jetbrains.kotlin.config.KotlinCompilerVersion
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

public object VersionedPluginClassLoading {
    private val cache = ConcurrentHashMap<String, ClassLoader>()

    @Deprecated("Binary compatibility", level = DeprecationLevel.HIDDEN)
    public fun resolve(anchor: Class<*>, id: String): URLClassLoader? =
        resolve(anchor, id) as? URLClassLoader

    public fun resolve(anchor: Class<*>, id: String): ClassLoader? {
        val parent = anchor.classLoader
        val currentVersion =
            KotlinCompilerVersion.getVersion()
                ?.let(::KotlinToolingVersion)
                ?.let(CompilerVersionAliases::map)
        if (currentVersion == null) return null
        return cache.getOrPut(id) { resolveUncached(parent, id, currentVersion) }
    }

    private fun resolveUncached(
        classLoader: ClassLoader,
        id: String,
        currentVersion: KotlinToolingVersion,
    ): ClassLoader {
        val paths = buildList {
            addOverlayAndDependencies(id, currentVersion) {
                classLoader
                    .getResources(it.invariantSeparatorsPathString)
                    .asSequence()
                    .map(URL::readText)
            }
        }
        return PluginClassLoader(id, classLoader, paths, classLoader.parent)
    }

    private class PluginClassLoader(
        val id: String,
        val classPath: ClassLoader,
        val paths: List<Path>,
        parent: ClassLoader,
    ) : ClassLoader(parent), Closeable {
        override fun close() {
            cache.remove(id, this)
        }

        override fun findClass(name: String): Class<*> {
            val stream = paths.firstNotNullOfOrNull {
                val segments = name.split(".")
                val pkg = segments.dropLast(1).fold(it, Path::resolve)
                classPath.getResourceAsStream(
                    pkg.resolve("${segments.last()}.class").invariantSeparatorsPathString,
                )
            }
            stream
                ?: throw ClassNotFoundException(
                    name,
                    IllegalStateException("Could not find class in paths: $paths"),
                )
            val bytes = stream.use { it.readBytes() }
            return defineClass(name, bytes, 0, bytes.size)
        }

        override fun findResource(name: String): URL? = paths.firstNotNullOfOrNull {
            classPath.getResource(
                it.resolveInvariantSeparatorsPath(name).invariantSeparatorsPathString,
            )
        }

        override fun findResources(name: String): Enumeration<URL> =
            paths
                .asSequence()
                .flatMap {
                    classPath
                        .getResources(
                            it.resolveInvariantSeparatorsPath(name).invariantSeparatorsPathString,
                        )
                        .asSequence()
                }
                .iterator()
                .asEnumeration()

        private fun <T> Iterator<T>.asEnumeration(): Enumeration<T> =
            object : Enumeration<T> {
                override fun hasMoreElements(): Boolean = hasNext()

                override fun nextElement(): T = next()
            }

        private fun Path.resolveInvariantSeparatorsPath(
            invariantSeparatorsPathString: String,
        ): Path = invariantSeparatorsPathString.split("/").fold(this, Path::resolve)
    }
}
