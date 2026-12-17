package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.declarations.IrFile

context(context: IrPluginContext)
public actual val finderForBuiltins: DeclarationFinder
    get() = context.finderForBuiltins()

context(context: IrPluginContext)
public actual val IrFile.finderForSource: DeclarationFinder
    get() = context.finderForSource(this)
