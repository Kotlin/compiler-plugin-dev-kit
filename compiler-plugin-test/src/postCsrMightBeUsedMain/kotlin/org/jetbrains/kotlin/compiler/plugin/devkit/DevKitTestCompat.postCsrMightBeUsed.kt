package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic
import org.jetbrains.kotlin.fir.resolve.diagnostics.ContextSensitiveResolutionMightBeUsed

public actual fun List<ConeDiagnostic>.hasCsrMightBeUsedCompat(): Boolean =
    ContextSensitiveResolutionMightBeUsed in this
