/*
 * Copyright 2010-2025 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.compiler.plugin.devkit.runners

import org.jetbrains.kotlin.compiler.plugin.devkit.backendTestPhase
import org.jetbrains.kotlin.compiler.plugin.devkit.handlers.BackportedFirDiagnosticsHandler
import org.jetbrains.kotlin.compiler.plugin.devkit.handlers.BackportedFirDumpHandler
import org.jetbrains.kotlin.compiler.plugin.devkit.handlers.BackportedIrDiagnosticsHandler
import org.jetbrains.kotlin.compiler.plugin.devkit.registerTagsGeneratorChecker
import org.jetbrains.kotlin.compiler.plugin.devkit.useFailureSuppressorsCompat
import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.TargetBackend
import org.jetbrains.kotlin.test.backend.BlackBoxCodegenSuppressor.SuppressionChecker
import org.jetbrains.kotlin.test.backend.handlers.NoFirCompilationErrorsHandler
import org.jetbrains.kotlin.test.backend.handlers.NoIrCompilationErrorsHandler
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.builders.configureFirHandlersStep
import org.jetbrains.kotlin.test.builders.configureIrHandlersStep
import org.jetbrains.kotlin.test.builders.configureJvmArtifactsHandlersStep
import org.jetbrains.kotlin.test.configuration.commonBackendHandlersForCodegenTest
import org.jetbrains.kotlin.test.configuration.configureCommonDiagnosticTestPaths
import org.jetbrains.kotlin.test.configuration.setupJvmPipelineSteps
import org.jetbrains.kotlin.test.directives.DiagnosticsDirectives.DIAGNOSTICS
import org.jetbrains.kotlin.test.directives.LanguageSettingsDirectives.LANGUAGE
import org.jetbrains.kotlin.test.directives.TestPhaseDirectives.LATEST_PHASE_IN_PIPELINE
import org.jetbrains.kotlin.test.directives.configureFirParser
import org.jetbrains.kotlin.test.frontend.fir.FirFailingTestSuppressor
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirCfgConsistencyHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirCfgDumpHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDistinctSourceElementsHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirInferenceLogsHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirResolvedTypesVerifier
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirScopeDumpHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirVFirDumpHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.NonSourceErrorMessagesHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.PsiLightTreeMetaInfoProcessor
import org.jetbrains.kotlin.test.services.PhasedPipelineChecker

public abstract class BackportedFirPhasedDiagnosticTest(
    vararg config: TestConfigurationBuilder.() -> Unit,
    parser: FirParser = FirParser.LightTree,
) :
    DevKitTest(
        {
            defaultDirectives {
                LATEST_PHASE_IN_PIPELINE with backendTestPhase
                LANGUAGE + "+EnableDfaWarningsInK2"
                DIAGNOSTICS with DEFAULT_UNUSED_DIAGNOSTICS.map { "-$it" }
            }

            // CHANGED: should be setupJvmPipelineStepsWithoutCompilationErrorHandlers
            setupJvmPipelineSteps(parser)
            configureFirParser(parser)
            configureCommonDiagnosticTestPaths()

            setupHandlersForDiagnosticTest()
            configureFirHandlersStep { useHandlers(::NoFirCompilationErrorsHandler) }
            registerTagsGeneratorChecker()

            configureIrHandlersStep {
                useHandlers(
                    ::BackportedIrDiagnosticsHandler,
                    ::NoIrCompilationErrorsHandler,
                )
            }

            configureJvmArtifactsHandlersStep {
                commonBackendHandlersForCodegenTest(includeNoCompilationErrorsHandler = false)
            }

            useMetaInfoProcessors(::PsiLightTreeMetaInfoProcessor)
            useAfterAnalysisCheckers(::NonSourceErrorMessagesHandler)
            useFailureSuppressorsCompat(::PhasedPipelineChecker, ::FirFailingTestSuppressor)
            enableMetaInfoHandler()
            useAdditionalService { SuppressionChecker(it, null) }
        },
        *config,
        targetBackend = TargetBackend.JVM_IR,
    )

/** The list of `UNUSED_*` diagnostics which are disabled by default within diagnostic tests. */
public val DEFAULT_UNUSED_DIAGNOSTICS: List<String> =
    listOf(
        "UNUSED_VARIABLE",
        "UNUSED_PARAMETER",
        "UNUSED_ANONYMOUS_PARAMETER",
        "UNUSED_DESTRUCTURED_PARAMETER_ENTRY",
        "UNUSED_TYPEALIAS_PARAMETER",
        "UNUSED_VALUE",
        "UNUSED_CHANGED_VALUE",
        "UNUSED_EXPRESSION",
        "UNUSED_LAMBDA_EXPRESSION",
    )

public fun TestConfigurationBuilder.setupHandlersForDiagnosticTest() {
    configureFirHandlersStep {
        useHandlers(
            ::BackportedFirDiagnosticsHandler,
            ::BackportedFirDumpHandler,
            ::FirCfgDumpHandler,
            ::FirVFirDumpHandler,
            ::FirInferenceLogsHandler,
            ::FirCfgConsistencyHandler,
            ::FirResolvedTypesVerifier,
            ::FirScopeDumpHandler,
            ::FirDistinctSourceElementsHandler,
        )
    }
}
