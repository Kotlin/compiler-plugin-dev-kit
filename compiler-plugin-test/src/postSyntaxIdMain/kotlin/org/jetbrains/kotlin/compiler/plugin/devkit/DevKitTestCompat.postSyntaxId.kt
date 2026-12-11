package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.syntax.KotlinSyntaxNodeTypeIds

public actual fun KtSourceElement.isLambdaArgumentOrBlockCompat(): Boolean =
    syntaxId == KotlinSyntaxNodeTypeIds.LAMBDA_ARGUMENT || syntaxId == KotlinSyntaxNodeTypeIds.BLOCK

public actual fun KtSourceElement.isQualifiedAccessExpressionCompat(): Boolean =
    syntaxId == KotlinSyntaxNodeTypeIds.DOT_QUALIFIED_EXPRESSION ||
        syntaxId == KotlinSyntaxNodeTypeIds.SAFE_ACCESS_EXPRESSION
