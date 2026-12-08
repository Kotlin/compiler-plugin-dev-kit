package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.ir.InternalSymbolFinderAPI
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.model.SimpleDirective
import org.jetbrains.kotlin.test.frontend.fir.FirOutputArtifact
import org.jetbrains.kotlin.test.frontend.fir.FirOutputPartForDependsOnModule
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDumpHandler.Companion.collectFilesForRendering
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.model.TestModule

public actual fun collectFilesForRenderingCompat(
    module: TestModule,
    info: FirOutputArtifact,
    part: FirOutputPartForDependsOnModule,
): List<FirFile> = collectFilesForRendering(module, info, part)

public actual val IrBackendInput.irBuiltInsCompat: IrBuiltIns
    get() = irBuiltIns

@OptIn(InternalSymbolFinderAPI::class)
public actual fun IrBackendInput.findClassCompat(classId: ClassId): IrClassSymbol? =
    irBuiltIns.symbolFinder.findClass(classId)

public actual val FirOutputArtifact.mainFirFilesByTestFileCompat: Map<TestFile, FirFile>
    get() = mainFirFilesByTestFile

public actual fun Severity.toCompilerMessageSeverityCompat(): CompilerMessageSeverity =
    toCompilerMessageSeverity()

public actual val forceRenderArgumentsDirectiveCompat: SimpleDirective
    get() = FirDiagnosticsDirectives.RENDER_DIAGNOSTIC_ARGUMENTS
