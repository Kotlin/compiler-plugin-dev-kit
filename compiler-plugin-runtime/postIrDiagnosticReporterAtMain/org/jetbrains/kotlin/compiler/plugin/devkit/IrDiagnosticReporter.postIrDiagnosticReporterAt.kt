package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile

public actual fun IrDiagnosticReporter.atCompat(
    irElement: IrElement,
    containingIrFile: IrFile,
    sourceElement: AbstractKtSourceElement?,
): IrDiagnosticContext = at(irElement, containingIrFile, sourceElement)
