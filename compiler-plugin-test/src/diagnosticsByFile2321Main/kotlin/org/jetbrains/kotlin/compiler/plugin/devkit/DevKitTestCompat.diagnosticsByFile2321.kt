package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.impl.BaseDiagnosticsCollector

internal actual fun BaseDiagnosticsCollector.diagnosticsForFileCompat(
    path: String?,
): List<KtDiagnostic>? = diagnosticsByFile.entries.firstOrNull { it.key?.path == path }?.value
