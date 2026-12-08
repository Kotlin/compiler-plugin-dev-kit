/*
 * Copyright 2010-2023 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.compiler.plugin.devkit.handlers

import org.jetbrains.kotlin.compiler.plugin.devkit.TestDumpDirectives
import org.jetbrains.kotlin.compiler.plugin.devkit.diagnosticsForFileCompat
import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.backend.handlers.AbstractIrHandler
import org.jetbrains.kotlin.test.backend.handlers.findByPath
import org.jetbrains.kotlin.test.backend.ir.IrBackendInput
import org.jetbrains.kotlin.test.directives.DiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.model.DirectivesContainer
import org.jetbrains.kotlin.test.directives.model.singleOrZeroValue
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.*

public class BackportedIrDiagnosticsHandler(
    testServices: TestServices,
    private val diagnosticsDumpFileExtension: String = IR_DIAG,
) : AbstractIrHandler(testServices) {
    public companion object {
        public const val IR_DIAG: String = ".ir.diag.txt"
        public const val LOWERED_IR_DIAG: String = ".lowered.ir.diag.txt"

        public val forLoweredIr: Constructor<BackportedIrDiagnosticsHandler>
            get() = { BackportedIrDiagnosticsHandler(it, LOWERED_IR_DIAG) }
    }

    private val globalMetadataInfoHandler: GlobalMetadataInfoHandler
        get() = testServices.globalMetadataInfoHandler

    private val diagnosticsService: DiagnosticsService
        get() = testServices.diagnosticsService

    // CHANGED: upstream registers no directive containers, relying on the frontend handlers to
    // declare the containers this handler reads; the DevKit dump directives must also be
    // recognized when the handler is registered without them
    override val directiveContainers: List<DirectivesContainer>
        get() = listOf(DiagnosticsDirectives, FirDiagnosticsDirectives, TestDumpDirectives)

    override val additionalServices: List<ServiceRegistrationData>
        get() = listOf(service(::DiagnosticsService))

    private val fullDiagnosticsRenderer =
        FullDiagnosticsRenderer(
            DiagnosticsDirectives.RENDER_IR_DIAGNOSTICS_FULL_TEXT,
            diagnosticsDumpFileExtension,
            sharedWithBackendRenderAllDump = false,
        )

    override fun processModule(module: TestModule, info: IrBackendInput) {
        for (currentModule in testServices.moduleStructure.modules) {
            val lightTreeComparingModeEnabled =
                FirDiagnosticsDirectives.COMPARE_WITH_LIGHT_TREE in currentModule.directives
            val lightTreeEnabled =
                currentModule.directives.singleOrZeroValue(FirDiagnosticsDirectives.FIR_PARSER) ==
                    FirParser.LightTree
            for (file in currentModule.files) {
                val diagnostics =
                    file.findByPath(testServices) { path ->
                        info.diagnosticReporter.diagnosticsForFileCompat(path)
                    }
                if (diagnostics != null && diagnostics.isNotEmpty()) {
                    val diagnosticsMetadataInfos =
                        diagnostics.diagnosticCodeMetaInfos(
                            module,
                            file,
                            diagnosticsService,
                            globalMetadataInfoHandler,
                            lightTreeEnabled,
                            lightTreeComparingModeEnabled,
                        )
                    globalMetadataInfoHandler.addMetadataInfosForFile(
                        file,
                        diagnosticsMetadataInfos,
                    )
                    fullDiagnosticsRenderer.storeFullDiagnosticRender(
                        module,
                        diagnostics,
                        file,
                        testServices,
                    )
                }
            }
        }
    }

    override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
        fullDiagnosticsRenderer.assertCollectedDiagnostics(
            testServices,
            diagnosticsDumpFileExtension,
        )
    }
}
