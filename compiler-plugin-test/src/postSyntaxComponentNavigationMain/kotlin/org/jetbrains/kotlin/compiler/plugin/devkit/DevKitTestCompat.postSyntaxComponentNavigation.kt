package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.compiler.plugin.devkit.handlers.DebugDiagnosticConsumer
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.syntax.syntaxComponent
import org.jetbrains.kotlin.syntax.KotlinSyntaxNodeTypeIds

public actual fun KtSourceElement.parentAsSourceElementCompat(
    session: FirSession,
): KtSourceElement? =
    when (syntaxId) {
        KotlinSyntaxNodeTypeIds.REFERENCE_EXPRESSION ->
            with(session.syntaxComponent) { findParentSource(kind) }
        else -> null
    }

public actual fun KtSourceElement.operatorSignIfBinaryCompat(
    session: FirSession,
): KtSourceElement? =
    when (syntaxId) {
        KotlinSyntaxNodeTypeIds.BINARY_EXPRESSION ->
            with(session.syntaxComponent) { findOperationReferenceSource(kind) }
        else -> null
    }

public actual fun KtSourceElement.findSelectorOfQualifiedExpressionCompat(
    session: FirSession,
): KtSourceElement {
    val sourceElement = this
    return with(session.syntaxComponent) { sourceElement.findSelectorOfQualifiedSource() }
        ?: sourceElement
}

internal actual fun createDebugDiagnosticConsumerCompat(
    firFile: FirFile,
    result: MutableList<KtDiagnostic>,
    diagnosedRangesToDiagnosticNames: Map<IntRange, Set<String>>,
): DebugDiagnosticConsumer {
    // CHANGED: upstream >= 2.5.20-dev-7101 constructs the consumer with four arguments:
    // (session.syntaxComponent, result, diagnosedRanges, NonSuppressingDiagnosticContext(
    //     containingFile = null,
    //     languageVersionSettings = LanguageVersionSettingsImpl.DEFAULT,
    //     parseTreeKind = session.syntaxComponent.parseTreeKind,
    // )). The backport reduces the two extra arguments to the session: the navigation compat
    // functions above recover `session.syntaxComponent`, and the non-suppressing context is
    // dropped because nothing in the backported handler reads KtDiagnostic.context — debug-info
    // diagnostics are constructed with DiagnosticContext.Default by the era-4 ctor compat
    // (see DevKitTestCompat.postUnifiedKtDiagnostics).
    return DebugDiagnosticConsumer(
        result,
        diagnosedRangesToDiagnosticNames,
        firFile.moduleData.session,
    )
}
