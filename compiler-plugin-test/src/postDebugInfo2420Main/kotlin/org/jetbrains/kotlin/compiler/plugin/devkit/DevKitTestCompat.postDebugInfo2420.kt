package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElementKind
import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic
import org.jetbrains.kotlin.fir.resolve.diagnostics.ContextSensitiveResolutionMightBeUsedInsteadOfImport

public actual fun List<ConeDiagnostic>.hasCsrInsteadOfImportCompat(): Boolean =
    ContextSensitiveResolutionMightBeUsedInsteadOfImport in this

public actual fun KtSourceElementKind.isExtraDebugInfoKindCompat(): Boolean =
    this is KtFakeSourceElementKind.DesugaredIncrementOrDecrement && !isSecondGetReference
