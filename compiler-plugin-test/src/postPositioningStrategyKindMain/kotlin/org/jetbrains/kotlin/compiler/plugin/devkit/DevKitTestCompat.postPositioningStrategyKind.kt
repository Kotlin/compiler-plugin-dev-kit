package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.PositioningStrategyKind

public actual val KtDiagnosticFactory0.defaultPositioningStrategyKindCompat: PositioningStrategyKind
    get() = defaultPositioningStrategyKind

public actual val KtDiagnosticFactory1<*>.defaultPositioningStrategyKindCompat:
    PositioningStrategyKind
    get() = defaultPositioningStrategyKind
