@file:Suppress("UNUSED_PARAMETER")

package org.jetbrains.kotlin.diagnostics

import kotlin.reflect.KClass

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith("DiagnosticFactory0DelegateProvider(severity, positioningStrategy, container)"),
)
public fun DiagnosticFactory0DelegateProvider(
    severity: Severity,
    positioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory0DelegateProvider =
    DiagnosticFactory0DelegateProvider(severity, positioningStrategy, container)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith("DiagnosticFactory1DelegateProvider(severity, positioningStrategy, container)"),
)
public fun <A> DiagnosticFactory1DelegateProvider(
    severity: Severity,
    positioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory1DelegateProvider<A> =
    DiagnosticFactory1DelegateProvider(severity, positioningStrategy, container)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith("DiagnosticFactory2DelegateProvider(severity, positioningStrategy, container)"),
)
public fun <A, B> DiagnosticFactory2DelegateProvider(
    severity: Severity,
    positioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory2DelegateProvider<A, B> =
    DiagnosticFactory2DelegateProvider(severity, positioningStrategy, container)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith("DiagnosticFactory3DelegateProvider(severity, positioningStrategy, container)"),
)
public fun <A, B, C> DiagnosticFactory3DelegateProvider(
    severity: Severity,
    positioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory3DelegateProvider<A, B, C> =
    DiagnosticFactory3DelegateProvider(severity, positioningStrategy, container)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith("DiagnosticFactory4DelegateProvider(severity, positioningStrategy, container)"),
)
public fun <A, B, C, D> DiagnosticFactory4DelegateProvider(
    severity: Severity,
    positioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    container: KtDiagnosticsContainer,
): DiagnosticFactory4DelegateProvider<A, B, C, D> =
    DiagnosticFactory4DelegateProvider(severity, positioningStrategy, container)
