package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.declarations.FirFile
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

/**
 * The `testType` of the box codegen spec tests, for use by `SpecHelpersSourceFilesProvider`.
 * `2.5.20-dev-7612` changed the value from `codegen/box` to `box`.
 */
public expect val boxSpecHelpersTestType: String
