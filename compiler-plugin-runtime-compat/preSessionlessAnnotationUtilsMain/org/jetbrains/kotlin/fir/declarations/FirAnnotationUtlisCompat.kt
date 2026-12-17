// None of these overloads have ever existed! They're useful in preserving source compatibility
// though, if plugins are using `SessionHolder`.
package org.jetbrains.kotlin.fir.declarations

import org.jetbrains.kotlin.compiler.plugin.devkit.internal.SessionHolder
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.name.Name

context(c: SessionHolder)
public fun FirAnnotation.getBooleanArgument(name: Name): Boolean? =
    getBooleanArgument(name, c.session)

context(c: SessionHolder)
public fun FirAnnotation.getStringArgument(name: Name): String? = getStringArgument(name, c.session)

context(c: SessionHolder)
public fun FirAnnotation.getStringArrayArgument(name: Name): List<String>? =
    getStringArrayArgument(name, c.session)

context(c: SessionHolder)
public fun FirAnnotation.getKClassArgument(name: Name): ConeKotlinType? =
    getKClassArgument(name, c.session)
