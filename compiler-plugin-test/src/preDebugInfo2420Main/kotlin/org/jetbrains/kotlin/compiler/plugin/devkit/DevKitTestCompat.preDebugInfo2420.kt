package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtRealSourceElementKind
import org.jetbrains.kotlin.KtSourceElementKind
import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic

// CHANGED: the 2.4.20-Beta1 handler rework (ContextSensitiveResolutionMightBeUsedInsteadOfImport,
// DesugaredIncrementOrDecrement) isn't in any registered build before 2.4.20-dev-6724, so these
// diagnostics can't be produced on these versions.
public actual fun List<ConeDiagnostic>.hasCsrInsteadOfImportCompat(): Boolean = false

public actual val allowedKindsForDebugInfoCompat: Set<KtSourceElementKind> =
    setOf(
        KtRealSourceElementKind,
        KtFakeSourceElementKind.ReferenceInAtomicQualifiedAccess,
        KtFakeSourceElementKind.SmartCastExpression,
        KtFakeSourceElementKind.DelegatingConstructorCall,
        KtFakeSourceElementKind.ArrayAccessNameReference,
        KtFakeSourceElementKind.ArrayIndexExpressionReference,
        KtFakeSourceElementKind.DesugaredPlusAssign,
        KtFakeSourceElementKind.DesugaredMinusAssign,
        KtFakeSourceElementKind.DesugaredTimesAssign,
        KtFakeSourceElementKind.DesugaredDivAssign,
        KtFakeSourceElementKind.DesugaredRemAssign,
        KtFakeSourceElementKind.DesugaredPrefixDec,
        KtFakeSourceElementKind.DesugaredPrefixInc,
        KtFakeSourceElementKind.DesugaredPostfixDec,
        KtFakeSourceElementKind.DesugaredPostfixInc,
    )

// CHANGED: DesugaredIncrementOrDecrement doesn't exist before the 2.4.20-Beta1 handler rework.
public actual fun KtSourceElementKind.isExtraDebugInfoKindCompat(): Boolean = false
