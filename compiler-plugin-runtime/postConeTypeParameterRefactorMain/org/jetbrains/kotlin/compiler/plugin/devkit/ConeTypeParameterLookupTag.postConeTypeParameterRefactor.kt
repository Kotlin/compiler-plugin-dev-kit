package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.resolve.symbol
import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeTypeParameterLookupTag

public actual val ConeTypeParameterLookupTag.symbolCompat: FirTypeParameterSymbol
    get() = symbol
