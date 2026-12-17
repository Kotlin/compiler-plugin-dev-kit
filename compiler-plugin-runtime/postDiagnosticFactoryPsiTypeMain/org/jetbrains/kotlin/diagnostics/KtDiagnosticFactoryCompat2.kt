@file:Suppress("UNUSED_PARAMETER")

package org.jetbrains.kotlin.diagnostics

import kotlin.reflect.KClass
import org.jetbrains.kotlin.diagnostics.rendering.BaseDiagnosticRendererFactory

internal const val PSI_TYPE_REMOVAL_MESSAGE =
    "PSI type is no longer required for defining diagnostic factories. Remove the psiType argument."

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "KtDiagnosticFactory0(name, severity, defaultPositioningStrategy, rendererFactory)",
        ),
)
public fun KtDiagnosticFactory0(
    name: String,
    severity: Severity,
    defaultPositioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    rendererFactory: BaseDiagnosticRendererFactory,
): KtDiagnosticFactory0 =
    KtDiagnosticFactory0(name, severity, defaultPositioningStrategy, rendererFactory)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "KtDiagnosticFactory1(name, severity, defaultPositioningStrategy, rendererFactory)",
        ),
)
public fun <A> KtDiagnosticFactory1(
    name: String,
    severity: Severity,
    defaultPositioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    rendererFactory: BaseDiagnosticRendererFactory,
): KtDiagnosticFactory1<A> =
    KtDiagnosticFactory1(name, severity, defaultPositioningStrategy, rendererFactory)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "KtDiagnosticFactory2(name, severity, defaultPositioningStrategy, rendererFactory)",
        ),
)
public fun <A, B> KtDiagnosticFactory2(
    name: String,
    severity: Severity,
    defaultPositioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    rendererFactory: BaseDiagnosticRendererFactory,
): KtDiagnosticFactory2<A, B> =
    KtDiagnosticFactory2(name, severity, defaultPositioningStrategy, rendererFactory)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "KtDiagnosticFactory3(name, severity, defaultPositioningStrategy, rendererFactory)",
        ),
)
public fun <A, B, C> KtDiagnosticFactory3(
    name: String,
    severity: Severity,
    defaultPositioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    rendererFactory: BaseDiagnosticRendererFactory,
): KtDiagnosticFactory3<A, B, C> =
    KtDiagnosticFactory3(name, severity, defaultPositioningStrategy, rendererFactory)

@Deprecated(
    PSI_TYPE_REMOVAL_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "KtDiagnosticFactory4(name, severity, defaultPositioningStrategy, rendererFactory)",
        ),
)
public fun <A, B, C, D> KtDiagnosticFactory4(
    name: String,
    severity: Severity,
    defaultPositioningStrategy: PositioningStrategyKind,
    psiType: KClass<*>,
    rendererFactory: BaseDiagnosticRendererFactory,
): KtDiagnosticFactory4<A, B, C, D> =
    KtDiagnosticFactory4(name, severity, defaultPositioningStrategy, rendererFactory)
