package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.declarations.IrFile

/**
 * Creates a [DeclarationFinder] that can be used to reference declarations which are "builtin" for
 * the particular compiler plugin. It could be either kotlin builtin declarations from stdlib or
 * declarations from the library which is required for plugin to work (like
 * `kotlinx.serialization.Serializable` annotation for kotlinx.serialization plugin).
 *
 * (DevKit note: this refers to companion libraries)
 *
 * Reference to a declaration will be recorded to the incremental compilation as if this declaration
 * was referenced from all compiled files.
 */
context(context: IrPluginContext)
public expect val finderForBuiltins: DeclarationFinder

private fun finderForBuiltinsAlias(context: IrPluginContext): DeclarationFinder =
    context(context) { finderForBuiltins }

/**
 * Creates a [DeclarationFinder] that can be used to reference declarations which are "builtin" for
 * the particular compiler plugin. It could be either kotlin builtin declarations from stdlib or
 * declarations from the library which is required for plugin to work (like
 * `kotlinx.serialization.Serializable` annotation for kotlinx.serialization plugin).
 *
 * (DevKit note: this refers to companion libraries)
 *
 * Reference to a declaration will be recorded to the incremental compilation as if this declaration
 * was referenced from all compiled files.
 */
public val IrPluginContext.finderForBuiltins: DeclarationFinder
    get() = finderForBuiltinsAlias(this)

/**
 * Creates a [DeclarationFinder] that can be used to reference declarations which are "builtin" for
 * the particular compiler plugin. It could be either kotlin builtin declarations from stdlib or
 * declarations from the library which is required for plugin to work (like
 * `kotlinx.serialization.Serializable` annotation for kotlinx.serialization plugin).
 *
 * (DevKit note: this refers to companion libraries)
 *
 * Reference to a declaration will be recorded to the incremental compilation as if this declaration
 * was referenced from all compiled files.
 */
public fun IrPluginContext.finderForBuiltinsCompat(): DeclarationFinder =
    finderForBuiltinsAlias(this)

/**
 * Creates a [DeclarationFinder] that can be used to reference declarations from compiled sources.
 * Reference to a declaration will be recorded to the incremental compilation as reference from
 * [this] file
 */
context(context: IrPluginContext)
public expect val IrFile.finderForSource: DeclarationFinder

/**
 * Creates a [DeclarationFinder] that can be used to reference declarations from compiled sources.
 * Reference to a declaration will be recorded to the incremental compilation as reference from
 * [this] file
 */
public fun IrPluginContext.finderForSourceCompat(fromFile: IrFile): DeclarationFinder =
    fromFile.finderForSource

/**
 * Creates a [DeclarationFinder] using [finderForSource] if [this] is not null, or
 * [finderForBuiltins] otherwise.
 */
context(context: IrPluginContext)
public val IrFile?.finder: DeclarationFinder
    get() = this?.finderForSource ?: finderForBuiltins
