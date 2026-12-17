package org.jetbrains.kotlin.compiler.plugin.devkit.runners

import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.TargetBackend
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.runners.AbstractKotlinCompilerTest

@Deprecated(
    "Use the real commonConfigurationForJsTest instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "commonConfigurationForJsTest()",
            "org.jetbrains.kotlin.js.test.runners.commonConfigurationForJsTest",
        ),
)
public expect fun TestConfigurationBuilder.commonConfigurationForJsTestCompat()

@Deprecated(
    "Use the real setUpDefaultDirectivesForJsBoxTest instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "setUpDefaultDirectivesForJsBoxTest(parser)",
            "org.jetbrains.kotlin.js.test.runners.setUpDefaultDirectivesForJsBoxTest",
        ),
)
public expect fun TestConfigurationBuilder.setUpDefaultDirectivesForJsBoxTestCompat(
    parser: FirParser,
)

public expect fun createJsBoxTestDelegate(
    targetBackend: TargetBackend,
    pathToTestDir: String,
    testGroupOutputDirPrefix: String,
): AbstractKotlinCompilerTest
