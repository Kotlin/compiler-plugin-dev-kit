import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitCompilation
import org.jetbrains.kotlin.compiler.plugin.devkit.DevKitTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSetTree
import org.jetbrains.kotlin.gradle.plugin.sources.AbstractKotlinSourceSet
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.isDev
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

plugins {
    kotlin("multiplatform")
    pluginDevKit("compiler-library")
    id("devkit.publishing")
    alias(libs.plugins.tapmoc)
}

description = "Test utilities for a Kotlin compiler plugin that supports many Kotlin versions."

tapmoc { java(8) }

kotlin {
    explicitApi()

    sourceSets.commonMain.dependencies {
        api(pluginDevKit("version-resolution"))
        api(project(":compiler-plugin-runtime"))
        api(project(":compiler-plugin-test-compat"))
        api(kotlin("test-junit5"))
        api(kotlin("compiler-internal-test-framework"))
        api(kotlin("compiler"))
        implementation(libs.diff.utils)
    }
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}

pluginDevKit {
    // This *is* compiler-plugin-runtime, so it can't depend on itself.
    addRuntimeDependency = false

    // A trunk `dev` build has no for-IDE modules to resolve, unlike an `-ij` build, so the pinned
    // version is a CLI target.
    providers.gradleProperty("kotlin.compiler.plugin.devkit.pinnedDevVersion").orNull?.let {
        testAgainst(it, forIde = false)
    }

    versionHierarchy {
        split("2.5.20-dev-3434", "JvmCodegenDirectives")
        split("CodegenTestPhase") {
            it < KotlinToolingVersion("2.5.0-dev-8142") || it == KotlinToolingVersion("2.5.0-Beta1")
        }
        split("2.5.0-dev-5676", "LibraryProviderRemoval")
        split("TestInfrastructureException") {
            it < KotlinToolingVersion("2.4.20-dev-7600") ||
                it == KotlinToolingVersion("2.4.20-Beta1")
        }
        splitDev(2, 4, 20)
        splitDev(2, 3, 20)
        val firOnlyJsVersion = KotlinToolingVersion("2.3.20-dev-6046")
        groupVersionsCli("preFirOnlyJs") {
            it.toKotlinVersion() >= KotlinVersion(2, 3) && it < firOnlyJsVersion
        }
        groupVersionsCli("postFirOnlyJs") { it >= firOnlyJsVersion }

        splitDev(2, 3)
        split(KotlinToolingVersion("2.2.20-RC"), "DisableGeneratedFirTags")

        // The diagnostics-handler groups below must classify IDE builds by the dev build their IDE
        // branch was cut from: predicates are evaluated against `ideBranchPoint` (see
        // DevKitCompilerPlugin), so an `-ij` version inherits the cells of its same-baseline dev
        // build and never reaches a condition itself. Dev builds of a line can sort below a Beta
        // of the same base version while still postdating it, so their cells are pinned by the
        // earliest registered build that carries the change, not by the Beta.
        split("2.5.20-dev-6566", "PositioningStrategyKind")
        split("2.5.20-dev-5215", "SyntaxId")
        // `syntaxId` exists from dev-5215, but the FirSyntaxComponent navigation helpers only from
        // dev-7101 (bisected against the cached dev builds); dev-6103 keys the old psi/light-tree
        // bodies on `syntaxId`.
        groupVersions("syntaxIdTreeNavigation") {
            it in KotlinToolingVersion("2.5.20-dev-5215")..<KotlinToolingVersion("2.5.20-dev-7101")
        }
        split("2.5.20-dev-7101", "SyntaxComponentNavigation")
        // FunctionTypeConversion joined allowedKindsForDebugInfo between dev-8355 (absent) and
        // dev-9507 (present); dev-9507 sorts below 2.5.0-Beta2, hence the explicit dev-build
        // clause.
        groupVersions("postFunctionTypeConversion") {
            it >= KotlinToolingVersion("2.5.0-Beta2") ||
                (it.isDev &&
                    it.toKotlinVersion() >= KotlinVersion(2, 5, 0) &&
                    it >= KotlinToolingVersion("2.5.0-dev-9507"))
        }
        groupVersions("diagDebugInfoKinds2420") {
            it >= KotlinToolingVersion("2.4.20-dev-6724") &&
                it < KotlinToolingVersion("2.5.0-Beta2") &&
                !(it.isDev &&
                    it.toKotlinVersion() >= KotlinVersion(2, 5, 0) &&
                    it >= KotlinToolingVersion("2.5.0-dev-9507"))
        }
        // The 2.4.20-Beta1 handler rework (shrunken allowedKinds, DesugaredIncrementOrDecrement,
        // CSR_MIGHT_BE_USED_INSTEAD_OF_IMPORT) is in 2.4.20-dev-6724, the earliest registered build
        // of that line.
        split("2.4.20-dev-6724", "DebugInfo2420")
        split("2.4.0-Beta2", "FirIdenticalChecker")
        // BaseDiagnosticsCollector keyed its collected diagnostics by KtSourceFile only in the
        // 2.3.21 line and from 2.4.0-Beta2 on; 2.4.0-Beta1 reverted to the file-path key of every
        // older version, so the old shape has two ranges.
        groupVersions("diagnosticsByFilePath") {
            it.toKotlinVersion() < KotlinVersion(2, 3, 21) ||
                (it.toKotlinVersion() == KotlinVersion(2, 4, 0) &&
                    it < KotlinToolingVersion("2.4.0-Beta2"))
        }
        groupVersions("diagnosticsByFile2321") { it.toKotlinVersion() == KotlinVersion(2, 3, 21) }
        post(KotlinToolingVersion("2.4.0-Beta2"), "postDiagnosticsByFile")
        // ContextSensitiveResolutionMightBeUsed exists from 2.4.0-Beta1; 2.4.0-dev-2631 predates
        // it.
        split("2.4.0-Beta1", "CsrMightBeUsed")
        groupVersions("diagCtorContext") {
            it.toKotlinVersion() >= KotlinVersion(2, 4, 0) &&
                it.toKotlinVersion() < KotlinVersion(2, 5, 0)
        }
        postDev(KotlinVersion(2, 5, 0), "postUnifiedKtDiagnostics")
        groupVersions("diagCtorBaseContext") {
            it.toKotlinVersion() >= KotlinVersion(2, 3, 20) &&
                it.toKotlinVersion() < KotlinVersion(2, 4, 0)
        }
        // renderMessage() landed in the 2.2.20 dev line before dev-5812; the 2.2.0 line still needs
        // RootDiagnosticRendererFactory.
        split("RenderMessage") { it.toKotlinVersion() < KotlinVersion(2, 2, 20) }
        groupVersions("diagCallableOwnerBeta1") {
            it.toKotlinVersion() == KotlinVersion(2, 2, 20) &&
                it < KotlinToolingVersion("2.2.20-Beta2")
        }
        post(KotlinToolingVersion("2.2.20-Beta2"), "postRenderingInternals")
        split("SourcelessDiagnostics") {
            it < KotlinToolingVersion("2.2.20-dev-6624") ||
                it == KotlinToolingVersion("2.2.20-Beta1")
        }
        // FirDiagnosticCodeMetaRenderConfiguration.PLATFORM_TAG/METADATA_TAG and the KMP directives
        // they gate on exist from the 2.2.20 line (dev-5812 already has them); the 2.2.0 line
        // appends a plain "METADATA" attribute.
        split("KmpMetaInfoTags") { it.toKotlinVersion() < KotlinVersion(2, 2, 20) }
        // The METADATA_ONLY_COMPILATION guard joined the METADATA_TAG branch at 2.3.0-RC and its
        // directive doesn't exist below that, so the reference doesn't compile there; ij252
        // (branch point dev-5812) and ij253 (dev-9992, which sorts below 2.3.0-RC) resolve
        // frameworks without it.
        groupVersions("kmpMetaInfoTagsGuardless") {
            it.toKotlinVersion() >= KotlinVersion(2, 2, 20) && it < KotlinToolingVersion("2.3.0-RC")
        }
        groupVersions("postMetadataOnlyCompilation") { it >= KotlinToolingVersion("2.3.0-RC") }
    }
}

fun KotlinSourceSet.targetsMatch(condition: (DevKitTarget) -> Boolean) = compilationsMatch {
    condition(it.target)
}

fun KotlinSourceSet.compilationsMatch(condition: (DevKitCompilation) -> Boolean) =
    (this as AbstractKotlinSourceSet).compilations.all { it is DevKitCompilation && condition(it) }

kotlin.sourceSets {
    val jsMain = create("jsMain")
    jsMain.dependsOn(getByName("cliMain"))

    // TODO we could do this wiring automatically, but it'd look ugly in the "actual chooser" in IDE
    configureEach {
        if (!compilationsMatch { it.name == KotlinSourceSetTree.main.name }) return@configureEach
        if (this == jsMain) return@configureEach
        // stops the "redundant dependsOn" warning; has no other purpose.
        if (pluginDevKit.testAgainst.any { it.mainCompilation.defaultSourceSet == this })
            return@configureEach

        if (targetsMatch { !it.forIde && it.version.toKotlinVersion() >= KotlinVersion(2, 3) }) {
            dependsOn(getByName("jsMain"))
        }
    }
}
