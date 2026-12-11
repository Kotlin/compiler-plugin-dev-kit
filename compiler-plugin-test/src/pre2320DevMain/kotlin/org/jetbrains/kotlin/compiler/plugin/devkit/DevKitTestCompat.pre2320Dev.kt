package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtLightSourceElement
import org.jetbrains.kotlin.KtPsiSourceElement
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.cli.common.messages.AnalyzerWithCompilerReport
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtLightDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtLightSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.KtPsiDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtPsiSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.backend.utils.createFilesWithGeneratedDeclarations
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.model.SimpleDirective
import org.jetbrains.kotlin.test.frontend.fir.FirOutputArtifact
import org.jetbrains.kotlin.test.frontend.fir.FirOutputPartForDependsOnModule
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.model.TestModule

public actual fun collectFilesForRenderingCompat(
    module: TestModule,
    info: FirOutputArtifact,
    part: FirOutputPartForDependsOnModule,
): List<FirFile> {
    // CHANGED: exclude additional test files
    return buildList {
        // collect only files belonging to the specific parts and exclude additional test files
        info.allFirFiles.values.filterTo(this) { file ->
            file.moduleData == part.session.moduleData &&
                info.allFirFiles.entries.none {
                    it.value == file && it.key.isAdditional
                }
        }
        addAll(part.session.createFilesWithGeneratedDeclarations())
    }
}

public actual val IrBackendInput.irBuiltInsCompat: IrBuiltIns
    get() = irPluginContext.irBuiltIns

// Copied from https://github.com/JetBrains/kotlin/commit/382f3bb0f34cb9f7ca62e11023efd0aac5d9a5e2
public actual fun IrBackendInput.findClassCompat(classId: ClassId): IrClassSymbol? =
    irPluginContext.referenceClass(classId)

public actual val FirOutputArtifact.mainFirFilesByTestFileCompat: Map<TestFile, FirFile>
    get() = mainFirFiles

public actual fun createSimpleDiagnosticCompat(
    sourceElement: KtSourceElement,
    factory: KtDiagnosticFactory0,
): KtDiagnostic =
    when (sourceElement) {
        is KtPsiSourceElement ->
            KtPsiSimpleDiagnostic(
                sourceElement,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
            )
        is KtLightSourceElement ->
            KtLightSimpleDiagnostic(
                sourceElement,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
            )
    }

public actual fun createDiagnosticWithParameters1Compat(
    positionedElement: KtSourceElement,
    argument: String,
    factory: KtDiagnosticFactory1<String>,
): KtDiagnostic =
    when (positionedElement) {
        is KtPsiSourceElement ->
            KtPsiDiagnosticWithParameters1(
                positionedElement,
                argument,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
            )
        is KtLightSourceElement ->
            KtLightDiagnosticWithParameters1(
                positionedElement,
                argument,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
            )
    }

public actual fun Severity.toCompilerMessageSeverityCompat(): CompilerMessageSeverity =
    AnalyzerWithCompilerReport.convertSeverity(this)

public actual val forceRenderArgumentsDirectiveCompat: SimpleDirective
    get() = FirDiagnosticsDirectives.RENDER_DIAGNOSTICS_MESSAGES
