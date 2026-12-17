package org.jetbrains.kotlin.name

@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message =
        "Usage of ClassId.isLocal is discouraged as it has unclear semantics for cases like \"nested class of local class\". " +
            "Please use `isLocal` on the class itself, or add OptIn if you are sure the use is proper.",
)
// See also comment to FirClassLikeSymbol.isLocal
public annotation class ClassIdBasedLocality
