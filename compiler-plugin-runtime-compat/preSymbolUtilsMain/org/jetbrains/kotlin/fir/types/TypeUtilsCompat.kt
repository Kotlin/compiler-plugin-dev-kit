package org.jetbrains.kotlin.fir.types

import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.toRegularClassSymbol as realToRegularClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirRegularClassSymbol

/** Returns the FirRegularClass associated with this or null of something goes wrong. */
public fun FirTypeRef.toRegularClassSymbol(session: FirSession): FirRegularClassSymbol? =
    realToRegularClassSymbol(session)
