package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.containingClassForStaticMemberAttr
import org.jetbrains.kotlin.fir.containingClassLookupTag
import org.jetbrains.kotlin.fir.declarations.FirCallableDeclaration

public actual fun renderCallableOwnerCompat(callable: FirCallableDeclaration): String =
    buildString {
        append(callable.symbol.callableId.asFqNameForDebugInfo().asString())
        append(" in ")
        if (callable.containingClassForStaticMemberAttr == null) {
            append("implicit ")
        }
        append(callable.containingClassLookupTag()?.classId?.asFqNameString() ?: "<unknown>")
    }
