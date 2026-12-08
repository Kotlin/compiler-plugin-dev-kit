package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.diagnostics.KtDiagnostic

public actual fun KtDiagnostic.renderMessageCompat(): String = renderMessage()
