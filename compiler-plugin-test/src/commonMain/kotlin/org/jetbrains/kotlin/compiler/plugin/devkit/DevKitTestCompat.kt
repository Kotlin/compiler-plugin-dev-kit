package org.jetbrains.kotlin.compiler.plugin.devkit

import com.intellij.openapi.util.TextRange
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.KtSourceElementKind
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.compiler.plugin.devkit.handlers.DebugDiagnosticConsumer
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.PositioningStrategyKind
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.diagnostics.impl.BaseDiagnosticsCollector
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic
import org.jetbrains.kotlin.fir.expressions.FirTypeOperatorCall
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.builders.RegisteredDirectivesBuilder
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.directives.model.DirectivesContainer
import org.jetbrains.kotlin.test.directives.model.SimpleDirective
import org.jetbrains.kotlin.test.directives.model.SimpleDirectivesContainer
import org.jetbrains.kotlin.test.directives.model.StringDirective
import org.jetbrains.kotlin.test.frontend.fir.FirOutputArtifact
import org.jetbrains.kotlin.test.frontend.fir.FirOutputPartForDependsOnModule
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirAnalysisHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDiagnosticCodeMetaInfo
import org.jetbrains.kotlin.test.frontend.fir.handlers.KmpCompilationMode
import org.jetbrains.kotlin.test.model.AfterAnalysisChecker
import org.jetbrains.kotlin.test.model.BackendInputHandler
import org.jetbrains.kotlin.test.model.ServicesAndDirectivesContainer
import org.jetbrains.kotlin.test.model.TestFailureSuppressor
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.TestPhase
import org.jetbrains.kotlin.test.services.TestService
import org.jetbrains.kotlin.test.services.TestServices

@Deprecated(
    "use AfterAnalysisCheckerCompat",
    level = DeprecationLevel.ERROR,
    replaceWith =
        ReplaceWith(
            "object: AfterAnalysisCheckerCompat() { override fun check(thereWereFailures: Boolean) { check(testServices, thereWereFailures) } }",
        ),
)
public expect fun afterAnalysisChecker(
    testServices: TestServices,
    directives: List<DirectivesContainer>?,
    check: context(TestServices) (thereWereFailures: Boolean) -> Unit,
): AfterAnalysisChecker

@Deprecated(
    "this call might fail at runtime because its type doesn't match `TestFailureSuppressor`",
    level = DeprecationLevel.ERROR,
    replaceWith =
        ReplaceWith(
            "useFailureSuppressorsCompat(suppressors = checkers as Array<Constructor<TestFailureSuppressor>>, insertAtFirst = insertAtFirst)",
            "org.jetbrains.kotlin.test.Constructor",
            "org.jetbrains.kotlin.test.model.TestFailureSuppressor",
        ),
)
@JvmName("useFailureSuppressorsCompatBad")
public fun TestConfigurationBuilder.useFailureSuppressorsCompat(
    vararg checkers: Constructor<ServicesAndDirectivesContainer>,
    insertAtFirst: Boolean = false,
) {
    @Suppress("UNCHECKED_CAST", "KotlinConstantConditions")
    useFailureSuppressorsCompat(
        suppressors = checkers as Array<Constructor<TestFailureSuppressor>>,
        insertAtFirst = insertAtFirst,
    )
}

public expect fun TestConfigurationBuilder.useFailureSuppressorsCompat(
    vararg suppressors: Constructor<TestFailureSuppressor>,
    insertAtFirst: Boolean = false,
)

public expect fun RegisteredDirectivesBuilder.firIdenticalCompat()

@Deprecated(
    "Use the real `setupJvmPipelineSteps` instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "setupJvmPipelineSteps(parser)",
            "org.jetbrains.kotlin.test.configuration.setupJvmPipelineSteps",
        ),
)
public expect fun TestConfigurationBuilder.setupJvmPipelineSteps(parser: FirParser)

/**
 * Signals a failure caused by the test infrastructure itself (a violated internal invariant of the
 * test runner, handlers, etc.) as opposed to a failure of the code under test (e.g. a compiler
 * bug).
 *
 * Failures wrapped around a [TestInfrastructureException] are intentionally **not** suppressed by
 * [org.jetbrains.kotlin.test.model.TestFailureSuppressor]s, even when the test carries a matching
 * mute directive such as `IGNORE_BACKEND`. This guarantees that an infrastructure problem is always
 * reported instead of being silently turned into a green test, which would mask the real (unknown)
 * test status.
 *
 * Use it instead of [check]/[error] for asserting test-infrastructure invariants when the resulting
 * failure could be processed by failure suppressors.
 */
@Deprecated(
    "Use the real TestInfrastructureException instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "TestInfrastructureException(message, cause)",
            "org.jetbrains.kotlin.test.TestInfrastructureException",
        ),
)
public expect fun TestInfrastructureException(
    message: String,
    cause: Throwable? = null,
): RuntimeException

/**
 * Checks that the source elements of FIR declarations in the analyzed FIR files are distinct. See
 * [org.jetbrains.kotlin.test.frontend.fir.checkDistinctSourceElements] for more information.
 *
 * The handler checks FIR files *after* analysis, which means that FIR elements have already been
 * transformed. The tree might be different compared to its raw state, so the checker might not
 * catch all cases of duplicate source elements. To mitigate this, raw FIR files are covered by
 * `LightTreeDistinctSourceElementsTest` and `PsiDistinctSourceElementsTest`, which also check the
 * diagnostic test data.
 *
 * See `LLDistinctSourceElementsChecker` for the corresponding Analysis API checker.
 */
@Deprecated(
    "Use real FirDistinctSourceElementsHandler",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "FirDistinctSourceElementsHandler(testServices)",
            "org.jetbrains.kotlin.test.frontend.fir.handlers.FirDistinctSourceElementsHandler",
        ),
)
public expect fun FirDistinctSourceElementsHandler(testServices: TestServices): FirAnalysisHandler

@Deprecated(
    "Use ::LibraryProvider directly instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "::LibraryProvider",
            "org.jetbrains.kotlin.test.services.LibraryProvider",
        ),
)
public expect val libraryProviderCtor: Constructor<TestService>?

public expect val backendTestPhase: TestPhase

@Deprecated(
    "Use the real JvmCodegenDirectives instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "JvmCodegenDirectives",
            "org.jetbrains.kotlin.test.directives.JvmCodegenDirectives",
        ),
)
public expect object JvmCodegenDirectivesCompat : SimpleDirectivesContainer {
    public val JAVAC_OPTIONS: StringDirective

    public val CHECK_BYTECODE_TEXT: SimpleDirective

    public val CHECK_BYTECODE_LISTING: SimpleDirective

    // public val CHECK_JVM_FLAGS: SimpleDirective

    public val WITH_SIGNATURES: SimpleDirective

    public val IGNORE_ANNOTATIONS: SimpleDirective

    public val DONT_SORT_DECLARATIONS: SimpleDirective

    public val RUN_DEX_CHECKER: SimpleDirective

    public val IGNORE_DEXING: SimpleDirective

    // public val IGNORE_VALHALLA: SimpleDirective

    public val IGNORE_ERRORS: SimpleDirective

    public val TREAT_AS_ONE_FILE: SimpleDirective

    public val NO_CHECK_LAMBDA_INLINING: SimpleDirective

    public val SKIP_INLINE_CHECK_IN: StringDirective

    public val DUMP_SMAP: SimpleDirective

    public val NO_SMAP_DUMP: SimpleDirective

    public val SEPARATE_SMAP_DUMPS: SimpleDirective

    public val ATTACH_DEBUGGER: SimpleDirective

    public val REQUIRES_SEPARATE_PROCESS: SimpleDirective
}

public expect fun collectFilesForRenderingCompat(
    module: TestModule,
    info: FirOutputArtifact,
    part: FirOutputPartForDependsOnModule,
): List<FirFile>

public expect val IrBackendInput.irBuiltInsCompat: IrBuiltIns

public expect fun IrBackendInput.findClassCompat(classId: ClassId): IrClassSymbol?

// BaseDiagnosticsCollector keyed its collected diagnostics by file path, by KtSourceFile in the
// 2.3.21 line and from 2.4.0-Beta2 on. A miss must stay null: TestFile.findByPath retries the
// canonical file path only when its finder returns null.
internal expect fun BaseDiagnosticsCollector.diagnosticsForFileCompat(
    path: String?,
): List<KtDiagnostic>?

public expect val DISABLE_FIR_DUMP_HANDLER: SimpleDirective
public expect val DisableFirDumpHandlerContainer: SimpleDirectivesContainer

public expect fun TestConfigurationBuilder.registerTagsGeneratorChecker()

@Deprecated(
    "Use the real NoIrCompilationErrorsHandler instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "NoIrCompilationErrorsHandler(testServices)",
            "org.jetbrains.kotlin.test.backend.handlers.NoIrCompilationErrorsHandler",
        ),
)
public expect fun NoIrCompilationErrorsHandlerCompat(
    testServices: TestServices,
): BackendInputHandler<IrBackendInput>

public expect val DISABLE_GENERATED_FIR_TAGS: SimpleDirective
public expect val DisableGeneratedFirTagsContainer: SimpleDirectivesContainer

public expect val FirOutputArtifact.mainFirFilesByTestFileCompat: Map<TestFile, FirFile>

public expect fun KtDiagnostic.textRangesCompat(): List<TextRange>

public expect fun KtDiagnostic.renderMessageCompat(): String

public expect fun renderCallableOwnerCompat(callable: FirCallableDeclaration): String

public expect fun createSimpleDiagnosticCompat(
    sourceElement: KtSourceElement,
    factory: KtDiagnosticFactory0,
): KtDiagnostic

public expect fun createDiagnosticWithParameters1Compat(
    positionedElement: KtSourceElement,
    argument: String,
    factory: KtDiagnosticFactory1<String>,
): KtDiagnostic

public expect val KtDiagnosticFactory0.defaultPositioningStrategyKindCompat: PositioningStrategyKind

public expect val KtDiagnosticFactory1<*>.defaultPositioningStrategyKindCompat:
    PositioningStrategyKind

public expect fun List<ConeDiagnostic>.hasCsrMightBeUsedCompat(): Boolean

public expect fun List<ConeDiagnostic>.hasCsrInsteadOfImportCompat(): Boolean

// FirTypeOperatorCall.nonFatalDiagnostics exists only from the 2.4.20 line; before it, upstream
// handlers have no FirTypeOperatorCall CSR branch at all.
internal expect fun FirTypeOperatorCall.typeOperatorCallNonFatalDiagnosticsCompat():
    List<ConeDiagnostic>

public expect val allowedKindsForDebugInfoCompat: Set<KtSourceElementKind>

public expect fun KtSourceElementKind.isExtraDebugInfoKindCompat(): Boolean

public expect fun KtSourceElement.parentAsSourceElementCompat(session: FirSession): KtSourceElement?

public expect fun KtSourceElement.operatorSignIfBinaryCompat(session: FirSession): KtSourceElement?

public expect fun KtSourceElement.isLambdaArgumentOrBlockCompat(): Boolean

public expect fun KtSourceElement.isQualifiedAccessExpressionCompat(): Boolean

public expect fun KtSourceElement.findSelectorOfQualifiedExpressionCompat(
    session: FirSession,
): KtSourceElement

public expect val additionalAfterAnalysisCheckersCompat: List<Constructor<AfterAnalysisChecker>>

public expect fun Severity.toCompilerMessageSeverityCompat(): CompilerMessageSeverity

/**
 * `FirDiagnosticsDirectives.RENDER_DIAGNOSTICS_MESSAGES` below 2.3.20 and
 * `FirDiagnosticsDirectives.RENDER_DIAGNOSTIC_ARGUMENTS` from 2.3.20 on.
 */
public expect val forceRenderArgumentsDirectiveCompat: SimpleDirective

internal expect fun createDebugDiagnosticConsumerCompat(
    firFile: FirFile,
    result: MutableList<KtDiagnostic>,
    diagnosedRangesToDiagnosticNames: Map<IntRange, Set<String>>,
): DebugDiagnosticConsumer

public expect fun FirDiagnosticCodeMetaInfo.addKmpCompilationTagsCompat(
    module: TestModule,
    kmpCompilationMode: KmpCompilationMode?,
)
