package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirIdenticalChecker
import org.jetbrains.kotlin.test.model.AfterAnalysisChecker

public actual val additionalAfterAnalysisCheckersCompat: List<Constructor<AfterAnalysisChecker>> =
    listOf(::FirIdenticalChecker)
