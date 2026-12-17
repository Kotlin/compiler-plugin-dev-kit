package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.backend.common.extensions.DeclarationFinder
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId

context(context: IrPluginContext)
public actual val finderForBuiltins: DeclarationFinder
    get() = Finder(context)

context(context: IrPluginContext)
public actual val IrFile.finderForSource: DeclarationFinder
    get() = Finder(context)

/**
 * Compatibility note: this class is used for compilers before
 * [this commit](https://github.com/JetBrains/kotlin/commit/e4ed3198c95e10439f0377ce5e173ecef63de60c)
 * I.e. before `2.3.20-dev-4443` (we ignore `2.3.20-dev-4443`..<`2.3.20-dev-5117` since it's a tiny
 * period, and no IDE or Beta version uses it)
 *
 * That commit introduced type-alias expansion in `referenceClass`, and added `referenceClassifier`
 * as a replacement for `referenceTypeAlias`. We recreate this functionality, but we ignore the `is
 * FirAnonymousObjectSymbol -> shouldNotBeCalled()` branch since it's hard to recreate, and is very
 * unlikely to happen
 *
 * TODO: maybe recreate IC behavior? Needs a lot of testing!
 */
private class Finder(context: IrPluginContext) : DeclarationFinder, IrPluginContext by context {
    override fun findClass(classId: ClassId): IrClassSymbol? =
        referenceClass(classId) ?: referenceTypeAlias(classId)?.owner?.expandedType?.classOrNull

    override fun findClassifier(classId: ClassId): IrSymbol? =
        referenceClass(classId) ?: referenceTypeAlias(classId)

    override fun findConstructors(classId: ClassId): Collection<IrConstructorSymbol> =
        referenceConstructors(classId)

    override fun findFunctions(callableId: CallableId): Collection<IrSimpleFunctionSymbol> =
        referenceFunctions(callableId)

    override fun findProperties(callableId: CallableId): Collection<IrPropertySymbol> =
        referenceProperties(callableId)
}
