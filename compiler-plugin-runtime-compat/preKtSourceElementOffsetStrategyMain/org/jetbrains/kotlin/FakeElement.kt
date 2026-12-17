/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin

public fun KtSourceElement.fakeElement(
    newKind: KtFakeSourceElementKind,
    offsetStrategy: KtSourceElementOffsetStrategy = KtSourceElementOffsetStrategy.Default,
): KtSourceElement =
    when (offsetStrategy) {
        is KtSourceElementOffsetStrategy.Custom ->
            fakeElement(newKind, offsetStrategy.startOffset, offsetStrategy.endOffset)

        KtSourceElementOffsetStrategy.Default -> fakeElement(newKind, -1, -1)
    }
