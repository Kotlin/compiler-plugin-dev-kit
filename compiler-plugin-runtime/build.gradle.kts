import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

plugins {
    pluginDevKit("compiler-library")
    kotlin("multiplatform")
    id("devkit.publishing")
    alias(libs.plugins.tapmoc)
}

description =
    "Utilities and entry point classes for a Kotlin compiler plugin that supports many Kotlin versions."

tapmoc { java(8) }

kotlin {
    explicitApi()
    sourceSets.commonMain.dependencies {
        api(pluginDevKit("version-resolution"))
        api(project(":compiler-plugin-runtime-compat"))
    }
    sourceSets {
        entryPoint {
            dependencies { api(pluginDevKit("version-resolution")) }
            kotlin.srcDir("entryPoint")
        }
    }
}

pluginDevKit {
    // This *is* compiler-plugin-runtime, so it can't depend on itself.
    addRuntimeDependency = false

    useSimplifiedSourceSetLayout()

    providers.gradleProperty("kotlin.compiler.plugin.devkit.pinnedDevVersion").orNull?.let {
        testAgainst(it, forIde = false)
    }
    versionHierarchy {
        split("2.5.20-dev-5653", "DiagnosticFactoryPsiType")
        split("2.5.20-dev-4918", "PluginTypeResolver")

        // TODO simplify when we drop support for 2.5.20-dev-2623 bootstrap
        val declarationType = KotlinToolingVersion("2.5.20-dev-2998")
        val predicateMatching = KotlinToolingVersion("2.5.20-dev-1540")
        post(declarationType, "postDeclarationType")
        groupVersions("predicateMatchingKotlinTarget") { it in predicateMatching..<declarationType }
        pre(predicateMatching, "prePredicateMatching")

        val irDiagnosticReporterAtWithoutSourceElementVersion =
            KotlinToolingVersion("2.5.0-dev-6921")
        val irDiagnosticReporterAtVersion = KotlinToolingVersion("2.5.0-dev-9346")
        pre(irDiagnosticReporterAtWithoutSourceElementVersion, "preIrDiagnosticReporterAt")
        groupVersions("irDiagnosticReporterAtWithoutSourceElement") {
            it in
                irDiagnosticReporterAtWithoutSourceElementVersion..<irDiagnosticReporterAtVersion ||
                it == KotlinToolingVersion("2.5.0-Beta1")
        }
        groupVersions("postIrDiagnosticReporterAt") {
            it >= irDiagnosticReporterAtVersion && it != KotlinToolingVersion("2.5.0-Beta1")
        }

        val fakeElementMember = KotlinToolingVersion("2.5.0-dev-5651")
        val ktSourceElementOffsetStrategy = KotlinToolingVersion("2.3.0-dev-183")
        post(fakeElementMember, "postFakeElementMember")
        groupVersions("preFakeElementMember") {
            it in ktSourceElementOffsetStrategy..<fakeElementMember
        }
        pre(ktSourceElementOffsetStrategy, "preKtSourceElementOffsetStrategy")

        split("2.5.0-dev-1109", "ConeTypeParameterRefactor")
        split("2.4.20-dev-2793", "PluginGeneratedCustom")

        val hasWarningsForWErrorVersion = KotlinToolingVersion("2.4.0-dev-4697")
        val hasErrorsVersion = KotlinVersion(2, 3, 20)
        post(hasWarningsForWErrorVersion, "postHasWarningsForWError")
        groupVersions("preHasWarningsForWError") {
            it < hasWarningsForWErrorVersion && it.toKotlinVersion() >= hasErrorsVersion
        }
        pre("2.3.20-dev-1309", "preHasErrors")

        split("2.3.20-dev-5117", "DeclarationFinder")
    }
}
