package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.extensions.predicate.AbstractPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.DeclarationType

context(context: AbstractPredicate.BuilderContext<P>)
public actual fun <P : AbstractPredicate<P>> P.matchingCompat(type: DeclarationType): P =
    with(context) { matching(type) }
