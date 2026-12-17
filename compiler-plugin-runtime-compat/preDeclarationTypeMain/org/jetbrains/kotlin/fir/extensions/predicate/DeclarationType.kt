/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

// Modified from:
// https://github.com/JetBrains/kotlin/blob/16bb3d89581ef9b721903ccb5653b04b2fcaa93f/compiler/fir/tree/src/org/jetbrains/kotlin/fir/extensions/predicate/DeclarationType.kt

package org.jetbrains.kotlin.fir.extensions.predicate

import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.descriptors.annotations.KotlinTarget
import org.jetbrains.kotlin.fir.declarations.FirClass
import org.jetbrains.kotlin.fir.declarations.FirDeclaration
import org.jetbrains.kotlin.fir.declarations.FirResolvePhase
import org.jetbrains.kotlin.fir.extensions.FirExtensionApiInternals

/** Describes a particular kind of Kotlin declaration that can be matched. */
public sealed interface DeclarationType {
    /**
     * Checks if [declaration] matches this type.
     *
     * This call may happen at a very early [FirResolvePhase], likely just after the
     * [COMPILER_REQUIRED_ANNOTATIONS][FirResolvePhase.COMPILER_REQUIRED_ANNOTATIONS] phase. This
     * means that the specified [declaration] will not be resolved in any way. Only syntactical
     * information (FIR class type, origin, status, etc.) may safely be used to determine the type
     * of declaration. It is ***not*** possible, for example, to filter based on what super types a
     * [FirClass] may have within this function.
     */
    public fun matches(declaration: FirDeclaration): Boolean

    @OptIn(FirExtensionApiInternals::class)
    public companion object {
        /** Matches classes, interfaces, and all kinds of objects but not enum entries. */
        @JvmField
        public val CLASS: DeclarationType = KotlinTargetDeclarationType(KotlinTarget.CLASS)
        /** Matches classes only, not interfaces, objects, or local classes. */
        @JvmField
        public val CLASS_ONLY: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.CLASS_ONLY)
        /** Matches interfaces only, not classes or objects. */
        @JvmField
        public val INTERFACE: DeclarationType = KotlinTargetDeclarationType(KotlinTarget.INTERFACE)
        /** Matches objects (including standalone and companion) but not anonymous object. */
        @JvmField
        public val OBJECT: DeclarationType = KotlinTargetDeclarationType(KotlinTarget.OBJECT)
        /** Matches only standalone objects, not companion or anonymous objects. */
        @JvmField
        public val STANDALONE_OBJECT: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.STANDALONE_OBJECT)
        /** Matches only companion objects, not standalone or anonymous objects. */
        @JvmField
        public val COMPANION_OBJECT: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.COMPANION_OBJECT)
        @JvmField
        public val ENUM_CLASS: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.ENUM_CLASS)
        @JvmField
        public val ENUM_ENTRY: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.ENUM_ENTRY)
        @JvmField
        public val ANNOTATION_CLASS: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.ANNOTATION_CLASS)
        @JvmField
        public val TYPEALIAS: DeclarationType = KotlinTargetDeclarationType(KotlinTarget.TYPEALIAS)
        @JvmField
        public val CONSTRUCTOR: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.CONSTRUCTOR)
        /**
         * Matches all types of functions, including top-level, member, and companion-block
         * functions.
         */
        @JvmField
        public val FUNCTION: DeclarationType = KotlinTargetDeclarationType(KotlinTarget.FUNCTION)
        /** Matches only top-level functions, not member or companion-block functions. */
        @JvmField
        public val TOP_LEVEL_FUNCTION: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.TOP_LEVEL_FUNCTION)
        /** Matches only member functions, not top-level or companion-block functions. */
        @JvmField
        public val MEMBER_FUNCTION: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.MEMBER_FUNCTION)
        /**
         * Matches all types of properties, including top-level, member, and companion-block
         * properties.
         */
        @JvmField
        public val PROPERTY: DeclarationType = KotlinTargetDeclarationType(KotlinTarget.PROPERTY)
        /** Matches only top-level properties, not member or companion-block properties. */
        @JvmField
        public val TOP_LEVEL_PROPERTY: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.TOP_LEVEL_PROPERTY)
        /** Matches only member properties, not top-level or companion-block properties. */
        @JvmField
        public val MEMBER_PROPERTY: DeclarationType =
            KotlinTargetDeclarationType(KotlinTarget.MEMBER_PROPERTY)
    }

    /**
     * Allows implementing a custom type for matching declarations. See [matches] for restrictions
     * on implementing a custom type.
     */
    @ExperimentalCompilerApi public fun interface Custom : DeclarationType
}

@FirExtensionApiInternals
public class KotlinTargetDeclarationType(public val targets: Set<KotlinTarget>) : DeclarationType {
    public constructor(vararg targets: KotlinTarget) : this(setOf(*targets))

    /**
     * Returns whether [declaration] has one of [targets]. An empty [targets] set matches any
     * declaration.
     */
    override fun matches(declaration: FirDeclaration): Boolean = true
}
