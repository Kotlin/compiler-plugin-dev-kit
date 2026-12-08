package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.compiler.plugin.devkit.handlers.DebugDiagnosticConsumer
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.moduleData

internal actual fun createDebugDiagnosticConsumerCompat(
    firFile: FirFile,
    result: MutableList<KtDiagnostic>,
    diagnosedRangesToDiagnosticNames: Map<IntRange, Set<String>>,
): DebugDiagnosticConsumer =
    // CHANGED: upstream constructs the consumer with (result, diagnosedRangesToDiagnosticNames)
    // below 2.5.20-dev-7101; the trailing session is the backport's routing for the syntax
    // navigation compat functions, whose actuals on this side ignore it and read the source
    // element's own psi / light tree.
    DebugDiagnosticConsumer(result, diagnosedRangesToDiagnosticNames, firFile.moduleData.session)
