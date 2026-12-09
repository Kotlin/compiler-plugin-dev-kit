package __PACKAGE__

import java.lang.ref.SoftReference
import java.net.URL
import java.util.Collections
import java.util.Enumeration
import java.util.function.Supplier
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration

internal class DevKitRegistrar : CompilerPluginRegistrar() {
    override val pluginId: String = DevKitEntryPoint.PLUGIN_ID
    override val supportsK2: Boolean
        get() = true

    private val registrar: CompilerPluginRegistrar? by lazy {
        DevKitEntryPoint.registrar("__REGISTRAR_CLASS__")
    }

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        registrar?.run { registerExtensions(configuration) }
    }
}

internal class DevKitProcessor : CommandLineProcessor {
    override val pluginId: String = DevKitEntryPoint.PLUGIN_ID

    private val processor: CommandLineProcessor? by lazy {
        DevKitEntryPoint.processor("__PROCESSOR_CLASS__")
    }

    override val pluginOptions: Collection<AbstractCliOption>
        get() = processor?.pluginOptions ?: emptyList()

    override fun processOption(
        option: AbstractCliOption,
        value: String,
        configuration: CompilerConfiguration,
    ) {
        processor?.processOption(option, value, configuration)
    }
}

internal object DevKitEntryPoint {
    internal const val PLUGIN_ID = "__PLUGIN_ID__"

    private const val CLASS_LOADER_ID = "__CLASS_LOADER_ID__"

    private const val PLUGIN_DIR = "META-INF/kotlin/plugin/$CLASS_LOADER_ID/"

    private const val ENTRY_POINT_DIR = "${PLUGIN_DIR}entryPoint/"

    private const val PACKED_PAYLOAD = "${PLUGIN_DIR}packed.lzma"

    private const val REGISTRAR_CLASS =
        "org.jetbrains.kotlin.compiler.plugin.devkit.DevKitCompilerPluginRegistrar"

    private const val PROCESSOR_CLASS =
        "org.jetbrains.kotlin.compiler.plugin.devkit.DevKitCommandLineProcessor"

    // The decoded payload is several times larger than the classes of one version. The entry
    // point class loader and the plugin class loader each hold the files that they need, so the
    // garbage collector can take the rest.
    private var packedEntries: SoftReference<Map<String, ByteArray>>? = null

    /**
     * @return the files of the packed payload by their path in the jar, or null for a plain jar.
     */
    @Synchronized
    private fun packedEntries(): Map<String, ByteArray>? {
        packedEntries?.get()?.let {
            return it
        }
        val payload = DevKitEntryPoint::class.java.classLoader?.getResourceAsStream(PACKED_PAYLOAD)
        return payload?.use(DevKitPackedReader::read)?.also { packedEntries = SoftReference(it) }
    }

    private val entryPointClassLoader: ClassLoader? by
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
            val anchorLoader = DevKitEntryPoint::class.java.classLoader ?: return@lazy null
            EntryPointClassLoader(
                anchorLoader,
                anchorLoader.parent,
                packedEntries()?.filterKeys { it.startsWith(ENTRY_POINT_DIR) },
            )
        }

    internal fun registrar(registrarClass: String): CompilerPluginRegistrar? =
        create(REGISTRAR_CLASS, registrarClass) as? CompilerPluginRegistrar

    internal fun processor(processorClass: String): CommandLineProcessor? =
        create(PROCESSOR_CLASS, processorClass) as? CommandLineProcessor

    private fun create(className: String, userClass: String): Any? {
        val loader = entryPointClassLoader ?: return null
        return try {
            loader
                .loadClass(className)
                .getDeclaredConstructor(
                    Class::class.java,
                    String::class.java,
                    String::class.java,
                    Supplier::class.java,
                )
                .newInstance(
                    DevKitEntryPoint::class.java,
                    CLASS_LOADER_ID,
                    userClass,
                    Supplier { packedEntries() },
                )
        } catch (_: ClassNotFoundException) {
            error("Malformed JAR! Missing DevKit entry point class $className")
        }
    }

    /** @param packed the entry point files of a packed jar. Null for a plain jar. */
    private class EntryPointClassLoader(
        private val classPath: ClassLoader,
        parent: ClassLoader?,
        private val packed: Map<String, ByteArray>?,
    ) : ClassLoader(parent) {
        override fun findClass(name: String): Class<*> {
            val path = "$ENTRY_POINT_DIR${name.replace('.', '/')}.class"
            val bytes =
                (if (packed != null) packed[path]
                else classPath.getResourceAsStream(path)?.use { it.readBytes() })
                    ?: throw ClassNotFoundException(name)
            return defineClass(name, bytes, 0, bytes.size)
        }

        override fun findResource(name: String): URL? = findResources(name).toList().firstOrNull()

        override fun findResources(name: String): Enumeration<URL> {
            val path = "$ENTRY_POINT_DIR$name"
            return Collections.enumeration(
                if (packed != null)
                    listOfNotNull(packed[path]?.let { DevKitPackedReader.url(path, it) })
                else classPath.getResources(path).toList(),
            )
        }
    }
}
