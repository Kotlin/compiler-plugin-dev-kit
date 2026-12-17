// The facade class that a file's top-level declarations compile into is part of the published
// binary ABI. This file was renamed, so `@file:JvmName` keeps its pre-rename facade class.
@file:JvmName("DevKitTestCompat_pre250Dev5676Kt")

package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.services.LibraryProvider
import org.jetbrains.kotlin.test.services.TestService

@Deprecated(
    "Use ::LibraryProvider directly instead",
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "::LibraryProvider",
            "org.jetbrains.kotlin.test.services.LibraryProvider",
        ),
)
public actual val libraryProviderCtor: Constructor<TestService>?
    get() = ::LibraryProvider
