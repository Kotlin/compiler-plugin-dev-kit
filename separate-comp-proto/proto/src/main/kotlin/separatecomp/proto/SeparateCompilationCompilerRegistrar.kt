package separatecomp.proto

import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.extensions.ExtensionPointDescriptor
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter

@OptIn(ExperimentalCompilerApi::class)
class SeparateCompilationCompilerRegistrar : CompilerPluginRegistrar() {
    override val pluginId: String = SeparateCompilationGradlePlugin.PLUGIN_ID

    override val supportsK2: Boolean = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        @Suppress("UNCHECKED_CAST")
        (FirExtensionRegistrarAdapter as ExtensionPointDescriptor<FirExtensionRegistrar>)
            .registerExtension(FragmentSessionBootstrapperRegistrar())
    }
}
