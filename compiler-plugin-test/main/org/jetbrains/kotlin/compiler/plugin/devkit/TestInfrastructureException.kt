/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */
package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract
import org.jetbrains.kotlin.test.checkTestInfrastructure
import org.jetbrains.kotlin.test.testInfraError

/**
 * Throws a [TestInfrastructureException] if [value] is `false`.
 *
 * The drop-in replacement for [check] for test-infrastructure invariants whose violation must never
 * be masked by failure suppressors (see [TestInfrastructureException]).
 */
@OptIn(ExperimentalContracts::class)
@Deprecated(
    "Use real checkTestInfrastructure instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "checkTestInfrastructure(value, lazyMessage)",
            "org.jetbrains.kotlin.test.checkTestInfrastructure",
        ),
)
public inline fun checkTestInfrastructure(value: Boolean, lazyMessage: () -> String) {
    contract { returns() implies value }
    checkTestInfrastructure(value, lazyMessage)
}

@Deprecated(
    "Use real testInfraError instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "testInfraError(message)",
            "org.jetbrains.kotlin.test.testInfraError",
        ),
)
public fun testInfraError(message: String): Nothing = testInfraError(message)
