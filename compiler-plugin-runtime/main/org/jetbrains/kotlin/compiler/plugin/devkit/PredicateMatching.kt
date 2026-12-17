package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.extensions.predicate.AbstractPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.DeclarationType

context(context: AbstractPredicate.BuilderContext<P>)
public expect fun <P : AbstractPredicate<P>> P.matchingCompat(type: DeclarationType): P
