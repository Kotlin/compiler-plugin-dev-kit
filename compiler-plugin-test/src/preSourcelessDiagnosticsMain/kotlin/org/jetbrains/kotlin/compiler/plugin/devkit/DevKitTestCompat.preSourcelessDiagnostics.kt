package org.jetbrains.kotlin.compiler.plugin.devkit

import com.intellij.openapi.util.TextRange
import org.jetbrains.kotlin.diagnostics.KtDiagnostic

public actual fun KtDiagnostic.textRangesCompat(): List<TextRange> = textRanges
