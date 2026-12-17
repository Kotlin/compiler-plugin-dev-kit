package org.jetbrains.kotlin.test.model

import org.jetbrains.kotlin.test.WrappedException
import org.jetbrains.kotlin.test.checkTestInfrastructure
import org.jetbrains.kotlin.test.directives.model.Directive
import org.jetbrains.kotlin.test.directives.model.DirectivesContainer
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.moduleStructure

public typealias TestFailureSuppressor = AfterAnalysisChecker

// Modified from
// https://github.com/JetBrains/kotlin/blob/59ac6b92296e0b70a6e31021a5dff95bfe16bbb4/compiler/test-infrastructure/testFixtures/org/jetbrains/kotlin/test/model/TestFailureSuppressor.kt
public abstract class SimpleTestFailureSuppressor(testServices: TestServices) :
    TestFailureSuppressor(testServices) {
    public abstract fun testIsMuted(): Boolean

    final override fun suppressIfNeeded(
        failedAssertions: List<WrappedException>,
    ): List<WrappedException> {
        if (failedAssertions.isEmpty())
            try {
                checkIfTestShouldBeUnmuted()
            } catch (e: Throwable) {
                return listOf(e.wrap())
            }
        return if (testIsMuted()) emptyList() else failedAssertions
    }

    public abstract fun checkIfTestShouldBeUnmuted()
}

public abstract class TestFailureSuppressorBySingleDirective(
    public val suppressDirective: Directive,
    directivesContainer: DirectivesContainer,
    testServices: TestServices,
    final override val order: Order = Order.P3,
) : SimpleTestFailureSuppressor(testServices) {
    init {
        checkTestInfrastructure(suppressDirective in directivesContainer) {
            "Directive $suppressDirective not found in directives container"
        }
    }

    override val directiveContainers: List<DirectivesContainer> = listOf(directivesContainer)

    override fun checkIfTestShouldBeUnmuted() {
        if (testIsMuted()) {
            throw AssertionError(
                "Test contains $suppressDirective directive but no errors was reported. Please remove the directive",
            )
        }
    }

    override fun testIsMuted(): Boolean =
        suppressDirective in testServices.moduleStructure.allDirectives
}
