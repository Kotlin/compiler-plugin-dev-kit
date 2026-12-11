package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic

// CHANGED: ContextSensitiveResolutionMightBeUsed exists from 2.4.0-Beta1 (the registered
// 2.4.0-dev-2631 predates it), so the diagnostic can't be produced on these versions.
public actual fun List<ConeDiagnostic>.hasCsrMightBeUsedCompat(): Boolean = false
