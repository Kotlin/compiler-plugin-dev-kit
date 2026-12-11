package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic
import org.jetbrains.kotlin.fir.expressions.FirTypeOperatorCall
import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.WrappedException
import org.jetbrains.kotlin.test.builders.RegisteredDirectivesBuilder
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.configuration.setupJvmPipelineSteps as realSetupJvmPipelineSteps
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives.FIR_IDENTICAL
import org.jetbrains.kotlin.test.directives.model.DirectivesContainer
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirAnalysisHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDistinctSourceElementsHandler
import org.jetbrains.kotlin.test.model.AfterAnalysisChecker
import org.jetbrains.kotlin.test.model.TestFailureSuppressor
import org.jetbrains.kotlin.test.services.TestServices

@Deprecated(
    "use AfterAnalysisCheckerCompat",
    level = DeprecationLevel.ERROR,
    replaceWith =
        ReplaceWith(
            "object: AfterAnalysisCheckerCompat() { override fun check(thereWereFailures: Boolean) { check(testServices, thereWereFailures) } }",
        ),
)
public actual fun afterAnalysisChecker(
    testServices: TestServices,
    directives: List<DirectivesContainer>?,
    check: context(TestServices) (thereWereFailures: Boolean) -> Unit,
): AfterAnalysisChecker =
    object : AfterAnalysisChecker(testServices) {
        override fun check(failedAssertions: List<WrappedException>) =
            check(testServices, failedAssertions.isNotEmpty())
    }

public actual fun TestConfigurationBuilder.useFailureSuppressorsCompat(
    vararg suppressors: Constructor<TestFailureSuppressor>,
    insertAtFirst: Boolean,
) {
    useAfterAnalysisCheckers(checkers = suppressors, insertAtFirst = insertAtFirst)
}

public actual fun RegisteredDirectivesBuilder.firIdenticalCompat() {
    +FIR_IDENTICAL
}

@Deprecated(
    "Use the real `setupJvmPipelineSteps` instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "setupJvmPipelineSteps(parser)",
            "org.jetbrains.kotlin.test.configuration.setupJvmPipelineSteps",
        ),
)
public actual fun TestConfigurationBuilder.setupJvmPipelineSteps(parser: FirParser) {
    realSetupJvmPipelineSteps(parser)
}

// no-op implementation
@Deprecated(
    "Use real FirDistinctSourceElementsHandler",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "FirDistinctSourceElementsHandler(testServices)",
            "org.jetbrains.kotlin.test.frontend.fir.handlers.FirDistinctSourceElementsHandler",
        ),
)
public actual fun FirDistinctSourceElementsHandler(testServices: TestServices): FirAnalysisHandler =
    FirDistinctSourceElementsHandler(testServices)

// CHANGED: FirTypeOperatorCall.nonFatalDiagnostics exists only from the 2.4.20 line, and no
// upstream handler before it has a FirTypeOperatorCall CSR branch, so the list is always empty.
internal actual fun FirTypeOperatorCall.typeOperatorCallNonFatalDiagnosticsCompat():
    List<ConeDiagnostic> = emptyList()
