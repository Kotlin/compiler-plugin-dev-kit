/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.js.test.runners

import org.jetbrains.kotlin.js.test.converters.Fir2IrCliWebFacade
import org.jetbrains.kotlin.js.test.converters.FirCliWebFacade
import org.jetbrains.kotlin.js.test.converters.FirKlibSerializerCliWebFacade
import org.jetbrains.kotlin.js.test.ir.commonConfigurationForJsTest
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.model.FrontendKinds

public fun TestConfigurationBuilder.commonConfigurationForJsTest() {
    commonConfigurationForJsTest(
        targetFrontend = FrontendKinds.FIR,
        frontendFacade = ::FirCliWebFacade,
        frontendToIrConverter = ::Fir2IrCliWebFacade,
        serializerFacade = ::FirKlibSerializerCliWebFacade,
    )
}
