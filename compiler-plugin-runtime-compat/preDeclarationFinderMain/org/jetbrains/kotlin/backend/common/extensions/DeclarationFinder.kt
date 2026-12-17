package org.jetbrains.kotlin.backend.common.extensions

import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrConstructorSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId

public interface DeclarationFinder {
    /**
     * Returns a class associated with given [classId]. If there is a typealias with the [classId],
     * this function returns its expansion.
     *
     * If you need to access a not-expanded typealias, use [findClassifier] instead.
     */
    public fun findClass(classId: ClassId): IrClassSymbol?

    /** Returns a class or typealias associated with given [classId]. */
    public fun findClassifier(classId: ClassId): IrSymbol?

    /**
     * Returns constructors of a class associated with given [classId]. If there is a typealias with
     * the [classId], this function returns constructors of its expansion.
     */
    public fun findConstructors(classId: ClassId): Collection<IrConstructorSymbol>

    /** Returns functions with given [callableId]. */
    public fun findFunctions(callableId: CallableId): Collection<IrSimpleFunctionSymbol>

    /** Returns properties with given [callableId]. */
    public fun findProperties(callableId: CallableId): Collection<IrPropertySymbol>
}
