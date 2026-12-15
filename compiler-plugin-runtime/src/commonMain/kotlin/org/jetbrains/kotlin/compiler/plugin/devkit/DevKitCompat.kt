package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtFakeSourceElementKind
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.KtSourceElementOffsetStrategy as CompilerOffsetStrategy
import org.jetbrains.kotlin.fir.extensions.DeclarationGenerationContext
import org.jetbrains.kotlin.fir.extensions.PluginTypeResolver

@Deprecated("Binary compatibility", level = DeprecationLevel.HIDDEN)
@Suppress("DEPRECATION")
public expect fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    offsetStrategy: KtSourceElementOffsetStrategy = KtSourceElementOffsetStrategy.Default,
): KtSourceElement

@Deprecated(
    "Use the overload that takes the compiler's KtSourceElementOffsetStrategy instead",
    level = DeprecationLevel.WARNING,
)
@Suppress("DEPRECATION")
public fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    offsetStrategy: KtSourceElementOffsetStrategy,
): KtSourceElement =
    fakeElementCompat(
        newKind,
        when (offsetStrategy) {
            KtSourceElementOffsetStrategy.Default -> CompilerOffsetStrategy.Default
            is KtSourceElementOffsetStrategy.Custom.Delegated ->
                CompilerOffsetStrategy.Custom.Delegated(
                    offsetStrategy.startOffsetAnchor,
                    offsetStrategy.endOffsetAnchor,
                )

            is KtSourceElementOffsetStrategy.Custom.Initialized ->
                CompilerOffsetStrategy.Custom.Initialized(startOffset, endOffset)
        },
    )

/** Compatibility function for [KtSourceElement.fakeElement] */
public expect fun KtSourceElement.fakeElementCompat(
    newKind: KtFakeSourceElementKind,
    offsetStrategy: CompilerOffsetStrategy = CompilerOffsetStrategy.Default,
): KtSourceElement

/**
 * Compatibility function for [KtFakeSourceElementKind.PluginGenerated] [marker] is ignored pre
 * 2.4.20 since it's neither supported nor needed if [marker] is `null`,
 * [KtFakeSourceElementKind.PluginGenerated.Default] is used
 */
public expect fun pluginGeneratedSourceElementKind(marker: Any? = null): KtFakeSourceElementKind

/**
 * Compatibility function for [DeclarationGenerationContext.typeResolver]
 *
 * Returns `null` pre 2.5.20-dev-4918 since contexts are always built without a type resolver there
 */
public expect val DeclarationGenerationContext<*>.typeResolverCompat: PluginTypeResolver?

/**
 * Creates a plugin-generated fake source element using [fakeElementCompat]
 *
 * [marker] is ignored pre 2.4.20 since it's neither supported nor needed if [marker] is `null`,
 * [KtFakeSourceElementKind.PluginGenerated.Default] is used
 */
public fun KtSourceElement.pluginGenerated(
    marker: Any? = null,
    offsetStrategy: CompilerOffsetStrategy = CompilerOffsetStrategy.Default,
): KtSourceElement = fakeElementCompat(pluginGeneratedSourceElementKind(marker), offsetStrategy)

@Suppress("DEPRECATION")
@Deprecated("Binary compatibility", level = DeprecationLevel.HIDDEN)
public fun KtSourceElement.pluginGenerated(
    marker: Any? = null,
    offsetStrategy: KtSourceElementOffsetStrategy = KtSourceElementOffsetStrategy.Default,
): KtSourceElement = fakeElementCompat(pluginGeneratedSourceElementKind(marker), offsetStrategy)

@Suppress("DEPRECATION")
@Deprecated(
    "Use the overload that takes the compiler's KtSourceElementOffsetStrategy instead",
    level = DeprecationLevel.WARNING,
)
@JvmName("pluginGeneratedNonDefault")
public fun KtSourceElement.pluginGenerated(
    marker: Any? = null,
    offsetStrategy: KtSourceElementOffsetStrategy,
): KtSourceElement = fakeElementCompat(pluginGeneratedSourceElementKind(marker), offsetStrategy)
