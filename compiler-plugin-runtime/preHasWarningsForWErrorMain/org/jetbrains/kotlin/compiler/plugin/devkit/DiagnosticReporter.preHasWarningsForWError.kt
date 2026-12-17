package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.diagnostics.DiagnosticContext
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.diagnostics.KtDiagnostic

public actual fun delegatingDiagnosticReporter(
    delegate: DiagnosticReporter,
    onReport: (diagnostic: KtDiagnostic?, context: DiagnosticContext) -> Unit,
): DiagnosticReporter =
    object : DiagnosticReporter() {
        override val hasErrors: Boolean
            get() = delegate.hasErrors

        override fun report(diagnostic: KtDiagnostic?, context: DiagnosticContext) =
            onReport(diagnostic, context)
    }
