package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtLightSourceElement
import org.jetbrains.kotlin.KtPsiSourceElement
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.diagnostics.DiagnosticBaseContext
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtLightDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtLightSimpleDiagnostic
import org.jetbrains.kotlin.diagnostics.KtPsiDiagnosticWithParameters1
import org.jetbrains.kotlin.diagnostics.KtPsiSimpleDiagnostic

public actual fun createSimpleDiagnosticCompat(
    sourceElement: KtSourceElement,
    factory: KtDiagnosticFactory0,
): KtDiagnostic =
    when (sourceElement) {
        is KtPsiSourceElement ->
            KtPsiSimpleDiagnostic(
                sourceElement,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
                DiagnosticBaseContext.Default,
            )
        is KtLightSourceElement ->
            KtLightSimpleDiagnostic(
                sourceElement,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
                DiagnosticBaseContext.Default,
            )
    }

public actual fun createDiagnosticWithParameters1Compat(
    positionedElement: KtSourceElement,
    argument: String,
    factory: KtDiagnosticFactory1<String>,
): KtDiagnostic =
    when (positionedElement) {
        is KtPsiSourceElement ->
            KtPsiDiagnosticWithParameters1(
                positionedElement,
                argument,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
                DiagnosticBaseContext.Default,
            )
        is KtLightSourceElement ->
            KtLightDiagnosticWithParameters1(
                positionedElement,
                argument,
                factory.severity,
                factory,
                factory.defaultPositioningStrategy,
                DiagnosticBaseContext.Default,
            )
    }
