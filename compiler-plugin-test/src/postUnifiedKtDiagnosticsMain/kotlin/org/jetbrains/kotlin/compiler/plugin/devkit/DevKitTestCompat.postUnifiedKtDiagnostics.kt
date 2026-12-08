package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.diagnostics.DiagnosticContext
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtSimpleDiagnostic

// CHANGED: the positioning strategy is read through the compat property, because era 4 spans the
// 2.5.20-dev-6566 rename of `defaultPositioningStrategy` to `defaultPositioningStrategyKind`.
// `DiagnosticContext.Default` is passed instead of upstream's newer parse-tree-aware context:
// nothing in the backported handler reads `KtDiagnostic.context`, and debug-info diagnostics
// bypass suppression either way (syntax errors can't be suppressed).
public actual fun createSimpleDiagnosticCompat(
    sourceElement: KtSourceElement,
    factory: KtDiagnosticFactory0,
): KtDiagnostic =
    KtSimpleDiagnostic(
        sourceElement,
        factory.severity,
        factory,
        factory.defaultPositioningStrategyKindCompat,
        DiagnosticContext.Default,
    )

public actual fun createDiagnosticWithParameters1Compat(
    positionedElement: KtSourceElement,
    argument: String,
    factory: KtDiagnosticFactory1<String>,
): KtDiagnostic =
    KtDiagnosticWithParameters1(
        positionedElement,
        argument,
        factory.severity,
        factory,
        factory.defaultPositioningStrategyKindCompat,
        DiagnosticContext.Default,
    )
