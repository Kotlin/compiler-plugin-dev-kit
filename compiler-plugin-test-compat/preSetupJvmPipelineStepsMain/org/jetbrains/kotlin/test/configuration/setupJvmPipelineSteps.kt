package org.jetbrains.kotlin.test.configuration

import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.backend.ir.BackendCliJvmFacade
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.frontend.fir.Fir2IrCliJvmFacade
import org.jetbrains.kotlin.test.frontend.fir.FirCliJvmFacade
import org.jetbrains.kotlin.test.model.FrontendKinds

public fun TestConfigurationBuilder.setupJvmPipelineSteps(
    @Suppress("UNUSED_PARAMETER") parser: FirParser,
) {
    commonConfigurationForJvmTest(
        targetFrontend = FrontendKinds.FIR,
        frontendFacade = ::FirCliJvmFacade,
        frontendToBackendConverter = ::Fir2IrCliJvmFacade,
        backendFacade = ::BackendCliJvmFacade,
    )
}
