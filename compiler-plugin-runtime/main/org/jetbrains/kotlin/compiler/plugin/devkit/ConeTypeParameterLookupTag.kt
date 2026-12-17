package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.symbols.impl.FirTypeParameterSymbol
import org.jetbrains.kotlin.fir.types.ConeTypeParameterLookupTag

public expect val ConeTypeParameterLookupTag.symbolCompat: FirTypeParameterSymbol
