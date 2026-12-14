import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

plugins {
    kotlin("multiplatform")
    pluginDevKit("compiler-library")
    id("org.jetbrains.kotlin.compiler.plugin.devkit.separate-compilation-proto")
    id("devkit.publishing")
    alias(libs.plugins.tapmoc)
}

description =
    "Test compatibility declarations for a Kotlin compiler plugin that supports many Kotlin versions."

tapmoc { java(8) }

kotlin {
    explicitApi()

    sourceSets.commonMain.dependencies {
        api(kotlin("compiler-internal-test-framework"))
    }
}

pluginDevKit {
    // Nothing here uses `compiler-plugin-runtime`, so the default dependency on it would be
    // unused.
    addRuntimeDependency = false

    // A trunk `dev` build has no for-IDE modules to resolve, unlike an `-ij` build, so the pinned
    // version is a CLI target.
    providers.gradleProperty("kotlin.compiler.plugin.devkit.pinnedDevVersion").orNull?.let {
        testAgainst(it, forIde = false)
    }

    versionHierarchy {
        pre("2.5.20-dev-8028", "preParseTreeMetaInfoProcessor")
        pre("2.5.20-dev-3434", "preJvmCodegenDirectives")
        post("2.5.0-dev-5676", "postLibraryProviderRemoval")
        pre("2.4.20-dev-5744", "preTestInfrastructureException")
        pre("2.4.20-dev-2793", "preFirDistinctSourceElementsHandler")
        pre("2.4.20-dev-1633", "preTestFailureSuppressor")
        pre("2.4.20-dev-65", "preSetupJvmPipelineSteps")
        splitDev(2, 4, 20, "NonGroupingStageTestConfigurationBuilder")
        preDev(2, 4, "preNonGroupingPhaseTestConfigurationBuilder")

        pre("2.3.0-dev-5812", "preNoIrCompilationErrorsHandler")

        pre("2.2.20-dev-5747", "preTagsGeneratorChecker")
        pre("2.2.20-dev-5541", "preFirInferenceLogger")
        pre("2.2.20-dev-5430", "preBaselessSpecHelpersSourceFilesProvider")
        pre("2.2.0-Beta1", "preTestPhase")

        groupVersionsCli("preFirOnlyJs") {
            it.toKotlinVersion() >= KotlinVersion(2, 3) &&
                it < KotlinToolingVersion("2.3.20-dev-6046")
        }
    }
}

kotlin {
    sourceSets {
        named("preTestFailureSuppressorMain") {
            dependsOn(getByName("preTestInfrastructureExceptionMain"))
        }
    }
}
