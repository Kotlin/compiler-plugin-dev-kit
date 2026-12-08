package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtRealSourceElementKind
import org.jetbrains.kotlin.KtSourceElementKind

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
        KtFakeSourceElementKind.FunctionTypeConversion,
    )
