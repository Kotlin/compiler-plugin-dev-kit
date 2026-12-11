package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDiagnosticCodeMetaInfo
import org.jetbrains.kotlin.test.frontend.fir.handlers.KmpCompilationMode
import org.jetbrains.kotlin.test.model.TestModule

// CHANGED: upstream below 2.2.20 appends a plain "METADATA" attribute unconditionally
public actual fun FirDiagnosticCodeMetaInfo.addKmpCompilationTagsCompat(
    module: TestModule,
    kmpCompilationMode: KmpCompilationMode?,
) {
    if (kmpCompilationMode == KmpCompilationMode.METADATA) {
        attributes += "METADATA"
    }
}
