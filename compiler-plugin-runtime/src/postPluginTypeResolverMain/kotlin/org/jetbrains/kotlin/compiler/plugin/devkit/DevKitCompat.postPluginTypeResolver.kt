package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.fir.extensions.DeclarationGenerationContext
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver

public actual val DeclarationGenerationContext<*>.typeResolverCompat: PluginTypeResolver?
    get() = typeResolver
