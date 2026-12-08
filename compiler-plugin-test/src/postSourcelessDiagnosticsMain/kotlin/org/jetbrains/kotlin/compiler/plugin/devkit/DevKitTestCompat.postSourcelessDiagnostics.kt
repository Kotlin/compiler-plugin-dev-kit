package org.jetbrains.kotlin.compiler.plugin.devkit

import com.intellij.openapi.util.TextRange
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithSource
import org.jetbrains.kotlin.diagnostics.KtDiagnosticWithoutSource

public actual fun KtDiagnostic.textRangesCompat(): List<TextRange> =
    when (this) {
        is KtDiagnosticWithSource -> textRanges
        is KtDiagnosticWithoutSource -> listOf(firstRange)
    }
