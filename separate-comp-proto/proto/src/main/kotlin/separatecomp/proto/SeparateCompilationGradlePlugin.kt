package separatecomp.proto

import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilerPluginSupportPlugin
import org.jetbrains.kotlin.gradle.plugin.SubpluginArtifact
import org.jetbrains.kotlin.gradle.plugin.SubpluginOption

/**
 * Attaches the separate-compilation prototype compiler plugin to every Kotlin compilation of the
 * project it is applied to. Keep this vanilla on purpose: no DevKit APIs, so it can sit in its own
 * included build without dependency cycles.
 */
class SeparateCompilationGradlePlugin : KotlinCompilerPluginSupportPlugin {
    override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean = true

    override fun getCompilerPluginId(): String = PLUGIN_ID

    override fun getPluginArtifact(): SubpluginArtifact =
        SubpluginArtifact(
            groupId = "org.jetbrains.kotlin.compiler.plugin.devkit",
            artifactId = "proto",
            version = "0.1",
        )

    override fun applyToCompilation(kotlinCompilation: KotlinCompilation<*>) =
        kotlinCompilation.project.provider { emptyList<SubpluginOption>() }

    companion object {
        const val PLUGIN_ID =
            "org.jetbrains.kotlin.compiler.plugin.devkit.separate-compilation-proto"
    }
}
