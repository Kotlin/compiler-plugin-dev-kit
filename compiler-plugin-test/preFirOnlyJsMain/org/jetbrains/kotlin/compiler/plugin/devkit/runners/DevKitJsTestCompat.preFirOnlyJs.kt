// The facade class that a file's top-level declarations compile into is part of the published
// binary ABI. This file was renamed, so `@file:JvmName` keeps its pre-rename facade class.
@file:JvmName("DevKitJsTestCompat_pre2320DevCliKt")

package org.jetbrains.kotlin.compiler.plugin.devkit.runners

import org.jetbrains.kotlin.js.test.converters.Fir2IrCliWebFacade
import org.jetbrains.kotlin.js.test.converters.FirCliWebFacade
import org.jetbrains.kotlin.js.test.converters.FirKlibSerializerCliWebFacade
import org.jetbrains.kotlin.js.test.ir.AbstractJsBlackBoxCodegenTestBase
import org.jetbrains.kotlin.js.test.runners.commonConfigurationForJsTest
import org.jetbrains.kotlin.js.test.runners.setUpDefaultDirectivesForJsBoxTest
import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.TargetBackend
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.frontend.fir.FirOutputArtifact
import org.jetbrains.kotlin.test.model.BackendFacade
import org.jetbrains.kotlin.test.model.BinaryArtifacts
import org.jetbrains.kotlin.test.model.Frontend2BackendConverter
import org.jetbrains.kotlin.test.model.FrontendFacade
import org.jetbrains.kotlin.test.model.FrontendKinds
import org.jetbrains.kotlin.test.runners.AbstractKotlinCompilerTest

@Deprecated(
    "Use the real commonConfigurationForJsTest instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "commonConfigurationForJsTest()",
            "org.jetbrains.kotlin.js.test.runners.commonConfigurationForJsTest",
        ),
)
public actual fun TestConfigurationBuilder.commonConfigurationForJsTestCompat() {
    commonConfigurationForJsTest()
}

@Deprecated(
    "Use the real setUpDefaultDirectivesForJsBoxTest instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "setUpDefaultDirectivesForJsBoxTest(parser)",
            "org.jetbrains.kotlin.js.test.runners.setUpDefaultDirectivesForJsBoxTest",
        ),
)
public actual fun TestConfigurationBuilder.setUpDefaultDirectivesForJsBoxTestCompat(
    parser: FirParser,
) {
    setUpDefaultDirectivesForJsBoxTest(parser)
}

public actual fun createJsBoxTestDelegate(
    targetBackend: TargetBackend,
    pathToTestDir: String,
    testGroupOutputDirPrefix: String,
): AbstractKotlinCompilerTest =
    object :
        AbstractJsBlackBoxCodegenTestBase<FirOutputArtifact>(
            FrontendKinds.FIR,
            targetBackend,
            pathToTestDir,
            testGroupOutputDirPrefix,
        ) {
        override val frontendFacade: Constructor<FrontendFacade<FirOutputArtifact>>
            get() = ::FirCliWebFacade

        override val frontendToIrConverter:
            Constructor<Frontend2BackendConverter<FirOutputArtifact, IrBackendInput>>
            get() = ::Fir2IrCliWebFacade

        override val serializerFacade:
            Constructor<BackendFacade<IrBackendInput, BinaryArtifacts.KLib>>
            get() = ::FirKlibSerializerCliWebFacade

        override val backendFacades: JsBackendFacades
            get() = JsBackendFacades.WithRecompilation
    }
