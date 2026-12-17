package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.KtSourceElementOffsetStrategy as CompilerOffsetStrategy
import org.jetbrains.kotlin.fakeElement

@Deprecated("Binary compatibility", level = DeprecationLevel.HIDDEN)
@Suppress("DEPRECATION")
public actual fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    offsetStrategy: KtSourceElementOffsetStrategy,
): KtSourceElement = fakeElementCompat(newKind, offsetStrategy)

public actual fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    offsetStrategy: CompilerOffsetStrategy,
): KtSourceElement = fakeElement(newKind, offsetStrategy)
