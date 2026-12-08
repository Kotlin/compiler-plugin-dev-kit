package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.checkers.diagnostics.factories.DebugInfoDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.rendering.RootDiagnosticRendererFactory
import org.jetbrains.kotlin.fir.containingClassForStaticMemberAttr
import org.jetbrains.kotlin.fir.containingClassLookupTag
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration

public actual fun KtDiagnostic.renderMessageCompat(): String =
    RootDiagnosticRendererFactory(this).render(this)

public actual fun renderCallableOwnerCompat(callable: FirCallableDeclaration): String =
    DebugInfoDiagnosticFactory1.renderCallableOwner(
        callable.symbol.callableId,
        callable.containingClassLookupTag()?.classId,
        callable.containingClassForStaticMemberAttr == null,
    )
