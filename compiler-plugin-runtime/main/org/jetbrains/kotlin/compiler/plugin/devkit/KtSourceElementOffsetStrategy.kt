package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.KtSourceElement

private const val DEPRECATION_MESSAGE =
    "Use the compiler's org.jetbrains.kotlin.KtSourceElementOffsetStrategy instead, " +
        "which is identical and available on every supported version"

/** Compatibility counterpart of the compiler's `KtSourceElementOffsetStrategy` */
@Deprecated(
    DEPRECATION_MESSAGE,
    level = DeprecationLevel.WARNING,
    replaceWith =
        ReplaceWith(
            "KtSourceElementOffsetStrategy",
            "org.jetbrains.kotlin.KtSourceElementOffsetStrategy",
        ),
)
@Suppress("DEPRECATION")
public sealed class KtSourceElementOffsetStrategy {
    @Deprecated(
        DEPRECATION_MESSAGE,
        level = DeprecationLevel.WARNING,
        replaceWith =
            ReplaceWith(
                "KtSourceElementOffsetStrategy.Default",
                "org.jetbrains.kotlin.KtSourceElementOffsetStrategy",
            ),
    )
    public object Default : KtSourceElementOffsetStrategy()

    @Deprecated(
        DEPRECATION_MESSAGE,
        level = DeprecationLevel.WARNING,
        replaceWith =
            ReplaceWith(
                "KtSourceElementOffsetStrategy.Custom",
                "org.jetbrains.kotlin.KtSourceElementOffsetStrategy",
            ),
    )
    public sealed class Custom : KtSourceElementOffsetStrategy() {
        public abstract val startOffset: Int
        public abstract val endOffset: Int

        @Deprecated(
            DEPRECATION_MESSAGE,
            level = DeprecationLevel.WARNING,
            replaceWith =
                ReplaceWith(
                    "KtSourceElementOffsetStrategy.Custom.Delegated",
                    "org.jetbrains.kotlin.KtSourceElementOffsetStrategy",
                ),
        )
        public class Delegated(
            public val startOffsetAnchor: KtSourceElement,
            public val endOffsetAnchor: KtSourceElement,
        ) : Custom() {
            public override val startOffset: Int
                get() = startOffsetAnchor.startOffset

            public override val endOffset: Int
                get() = endOffsetAnchor.endOffset
        }

        @Deprecated(
            DEPRECATION_MESSAGE,
            level = DeprecationLevel.WARNING,
            replaceWith =
                ReplaceWith(
                    "KtSourceElementOffsetStrategy.Custom.Initialized",
                    "org.jetbrains.kotlin.KtSourceElementOffsetStrategy",
                ),
        )
        public class Initialized(
            public override val startOffset: Int,
            public override val endOffset: Int,
        ) : Custom()
    }
}
