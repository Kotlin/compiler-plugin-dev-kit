package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.test.WrappedException
import org.jetbrains.kotlin.test.model.AfterAnalysisChecker
import org.jetbrains.kotlin.test.services.TestServices

public actual abstract class AfterAnalysisCheckerCompat
actual constructor(testServices: TestServices) :
    AfterAnalysisChecker(testServices), AfterAnalysisCheckerCompatMethods {
    actual abstract override fun check(thereWereFailures: Boolean)

    override fun check(failedAssertions: List<WrappedException>) {
        check(thereWereFailures = failedAssertions.isNotEmpty())
    }
}
