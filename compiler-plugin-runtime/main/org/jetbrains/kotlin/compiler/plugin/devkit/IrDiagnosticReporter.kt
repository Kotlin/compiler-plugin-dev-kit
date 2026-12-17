package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile

/**
 * Compatibility function for [IrDiagnosticReporter.at]. On 2.5.0-Beta1, it ignores [sourceElement],
 * since that version doesn't support it
 */
public expect fun IrDiagnosticReporter.atCompat(
    irElement: IrElement,
    containingIrFile: IrFile,
    sourceElement: AbstractKtSourceElement? = null,
): IrDiagnosticContext
