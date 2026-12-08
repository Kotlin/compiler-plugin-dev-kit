package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtLightSourceElement
import org.jetbrains.kotlin.KtNodeTypes
import org.jetbrains.kotlin.KtPsiSourceElement
import org.jetbrains.kotlin.KtRealPsiSourceElement
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.diagnostics.findChildByType
import org.jetbrains.kotlin.diagnostics.selector
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.syntax.KotlinSyntaxNodeTypeIds
import org.jetbrains.kotlin.toKtLightSourceElement
import org.jetbrains.kotlin.toKtPsiSourceElement

// CHANGED: the session parameter exists only for the post-SyntaxComponentNavigation actuals; this
// shape (dev-5215 up to dev-7101) keys the pre-refactor psi/light-tree bodies on `syntaxId`.
public actual fun KtSourceElement.parentAsSourceElementCompat(
    session: FirSession,
): KtSourceElement? =
    when (syntaxId) {
        KotlinSyntaxNodeTypeIds.REFERENCE_EXPRESSION ->
            when (this) {
                is KtPsiSourceElement -> psi.parent.toKtPsiSourceElement(kind)
                is KtLightSourceElement ->
                    treeStructure
                        .getParent(lighterASTNode)
                        ?.toKtLightSourceElement(treeStructure, kind)
            }
        else -> null
    }

public actual fun KtSourceElement.operatorSignIfBinaryCompat(
    session: FirSession,
): KtSourceElement? =
    when (syntaxId) {
        KotlinSyntaxNodeTypeIds.BINARY_EXPRESSION ->
            when (this) {
                is KtPsiSourceElement ->
                    (psi as? KtBinaryExpression)?.operationReference?.toKtPsiSourceElement(kind)
                is KtLightSourceElement ->
                    treeStructure
                        .findChildByType(lighterASTNode, KtNodeTypes.OPERATION_REFERENCE)
                        ?.toKtLightSourceElement(treeStructure, kind)
            }
        else -> null
    }

public actual fun KtSourceElement.findSelectorOfQualifiedExpressionCompat(
    session: FirSession,
): KtSourceElement {
    if (this is KtPsiSourceElement) {
        val psi = (this.psi as KtQualifiedExpression).selectorExpression
        return psi?.let { KtRealPsiSourceElement(it) } ?: this
    }
    val tree = treeStructure
    val selector = tree.selector(lighterASTNode)
    if (selector == null) {
        return this
    }
    val startDelta = tree.getStartOffset(selector) - tree.getStartOffset(lighterASTNode)
    val endDelta = tree.getEndOffset(selector) - tree.getEndOffset(lighterASTNode)
    return KtLightSourceElement(selector, startOffset + startDelta, endOffset + endDelta, tree)
}
