package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile

// `at(sourceElement: AbstractKtSourceElement?, irElement: IrElement, containingFile: IrFile)` does
// not use `irElement`'s source as a fallback, unlike later versions
public actual fun IrDiagnosticReporter.atCompat(
    irElement: IrElement,
    containingIrFile: IrFile,
    sourceElement: AbstractKtSourceElement?,
): IrDiagnosticContext =
    if (sourceElement == null) {
        at(irElement, containingIrFile)
    } else {
        at(sourceElement, irElement, containingIrFile)
    }
