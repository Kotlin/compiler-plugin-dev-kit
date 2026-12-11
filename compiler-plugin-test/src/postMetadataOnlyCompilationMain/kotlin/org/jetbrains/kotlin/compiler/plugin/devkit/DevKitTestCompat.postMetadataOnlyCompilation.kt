package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.test.directives.ConfigurationDirectives.METADATA_ONLY_COMPILATION
import org.jetbrains.kotlin.test.directives.ConfigurationDirectives.SEPARATE_KMP_COMPILATION
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDiagnosticCodeMetaInfo
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDiagnosticCodeMetaRenderConfiguration
import org.jetbrains.kotlin.test.frontend.fir.handlers.KmpCompilationMode
import org.jetbrains.kotlin.test.model.TestModule

public actual fun FirDiagnosticCodeMetaInfo.addKmpCompilationTagsCompat(
    module: TestModule,
    kmpCompilationMode: KmpCompilationMode?,
) {
    if (
        SEPARATE_KMP_COMPILATION in module.directives &&
            kmpCompilationMode == KmpCompilationMode.PLATFORM
    ) {
        attributes += FirDiagnosticCodeMetaRenderConfiguration.PLATFORM_TAG
    }
    if (
        METADATA_ONLY_COMPILATION !in module.directives &&
            kmpCompilationMode == KmpCompilationMode.METADATA
    ) {
        attributes += FirDiagnosticCodeMetaRenderConfiguration.METADATA_TAG
    }
}
