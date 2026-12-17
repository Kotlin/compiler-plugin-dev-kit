package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.AbstractKtSourceElement
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile

// `2.5.0-Beta1` has no `at` overload that takes a source element, so the best this version can do
// is report at the element's own source.
public actual fun IrDiagnosticReporter.atCompat(
    irElement: IrElement,
    containingIrFile: IrFile,
    sourceElement: AbstractKtSourceElement?,
): IrDiagnosticContext = at(irElement, containingIrFile)
