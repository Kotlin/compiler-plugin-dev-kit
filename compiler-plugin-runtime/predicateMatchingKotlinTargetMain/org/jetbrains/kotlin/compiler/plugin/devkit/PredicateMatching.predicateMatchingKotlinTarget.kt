package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.extensions.FirExtensionApiInternals
import org.jetbrains.kotlin.fir.extensions.predicate.AbstractPredicate
import org.jetbrains.kotlin.fir.extensions.predicate.DeclarationType
import org.jetbrains.kotlin.fir.extensions.predicate.KotlinTargetDeclarationType

@OptIn(FirExtensionApiInternals::class)
context(context: AbstractPredicate.BuilderContext<P>)
public actual fun <P : AbstractPredicate<P>> P.matchingCompat(type: DeclarationType): P =
    if (type is KotlinTargetDeclarationType) with(context) { matching(type.targets) } else this
