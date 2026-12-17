package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.test.model.AfterAnalysisChecker
import org.jetbrains.kotlin.test.services.TestServices

internal interface AfterAnalysisCheckerCompatMethods {
    fun check(thereWereFailures: Boolean)
}

public expect abstract class AfterAnalysisCheckerCompat(testServices: TestServices) :
    AfterAnalysisChecker, AfterAnalysisCheckerCompatMethods {
    public abstract override fun check(thereWereFailures: Boolean)
}
