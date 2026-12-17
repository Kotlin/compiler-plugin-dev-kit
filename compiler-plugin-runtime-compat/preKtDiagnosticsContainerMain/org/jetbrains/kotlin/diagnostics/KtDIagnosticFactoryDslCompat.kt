@file:Suppress("UNUSED_PARAMETER")

package org.jetbrains.kotlin.diagnostics

import kotlin.reflect.KClass

public fun DiagnosticFactory0DelegateProvider(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory0DelegateProvider =
    DiagnosticFactory0DelegateProvider(
        severity,
        positioningStrategy,
        psiType,
    )

public fun <A> DiagnosticFactory1DelegateProvider(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory1DelegateProvider<A> =
    DiagnosticFactory1DelegateProvider(
        severity,
        positioningStrategy,
        psiType,
    )

public fun <A, B> DiagnosticFactory2DelegateProvider(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory2DelegateProvider<A, B> =
    DiagnosticFactory2DelegateProvider(
        severity,
        positioningStrategy,
        psiType,
    )

public fun <A, B, C> DiagnosticFactory3DelegateProvider(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory3DelegateProvider<A, B, C> =
    DiagnosticFactory3DelegateProvider(
        severity,
        positioningStrategy,
        psiType,
    )

public fun <A, B, C, D> DiagnosticFactory4DelegateProvider(
    severity: Severity,
    positioningStrategy: AbstractSourceElementPositioningStrategy,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory4DelegateProvider<A, B, C, D> =
    DiagnosticFactory4DelegateProvider(
        severity,
        positioningStrategy,
        psiType,
    )
