/*
 * Copyright 2010-2026 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.test.directives

import org.jetbrains.kotlin.test.directives.model.SimpleDirective
import org.jetbrains.kotlin.test.directives.model.SimpleDirectivesContainer
import org.jetbrains.kotlin.test.directives.model.StringDirective

/**
 * Backport of the `JvmCodegenDirectives` object, which was extracted from `CodegenTestDirectives`.
 * A typealias is not enough here: KT-64431 prevents imports like
 * `JvmCodegenDirectives.JAVAC_OPTIONS` with a typealias.
 */
public object JvmCodegenDirectives : SimpleDirectivesContainer() {
    public val JAVAC_OPTIONS: StringDirective = CodegenTestDirectives.JAVAC_OPTIONS
    public val CHECK_BYTECODE_TEXT: SimpleDirective = CodegenTestDirectives.CHECK_BYTECODE_TEXT
    public val CHECK_BYTECODE_LISTING: SimpleDirective =
        CodegenTestDirectives.CHECK_BYTECODE_LISTING

    // public val CHECK_JVM_FLAGS: SimpleDirective = CodegenTestDirectives.CHECK_JVM_FLAGS
    // public val IGNORE_VALHALLA: SimpleDirective = CodegenTestDirectives.IGNORE_VALHALLA

    public val WITH_SIGNATURES: SimpleDirective = CodegenTestDirectives.WITH_SIGNATURES
    public val IGNORE_ANNOTATIONS: SimpleDirective = CodegenTestDirectives.IGNORE_ANNOTATIONS
    public val DONT_SORT_DECLARATIONS: SimpleDirective =
        CodegenTestDirectives.DONT_SORT_DECLARATIONS
    public val RUN_DEX_CHECKER: SimpleDirective = CodegenTestDirectives.RUN_DEX_CHECKER
    public val IGNORE_DEXING: SimpleDirective = CodegenTestDirectives.IGNORE_DEXING
    public val IGNORE_ERRORS: SimpleDirective = CodegenTestDirectives.IGNORE_ERRORS
    public val TREAT_AS_ONE_FILE: SimpleDirective = CodegenTestDirectives.TREAT_AS_ONE_FILE
    public val NO_CHECK_LAMBDA_INLINING: SimpleDirective =
        CodegenTestDirectives.NO_CHECK_LAMBDA_INLINING
    public val SKIP_INLINE_CHECK_IN: StringDirective = CodegenTestDirectives.SKIP_INLINE_CHECK_IN
    public val DUMP_SMAP: SimpleDirective = CodegenTestDirectives.DUMP_SMAP
    public val NO_SMAP_DUMP: SimpleDirective = CodegenTestDirectives.NO_SMAP_DUMP
    public val SEPARATE_SMAP_DUMPS: SimpleDirective = CodegenTestDirectives.SEPARATE_SMAP_DUMPS
    public val ATTACH_DEBUGGER: SimpleDirective = CodegenTestDirectives.ATTACH_DEBUGGER
    public val REQUIRES_SEPARATE_PROCESS: SimpleDirective =
        CodegenTestDirectives.REQUIRES_SEPARATE_PROCESS

    init {
        // Pass-through members bypass `by directive()`, which is how a container registers its
        // directives, so the registry has to be filled by hand for `useDirectives` and friends to
        // see anything.
        registerDirective(CodegenTestDirectives.JAVAC_OPTIONS)
        registerDirective(CodegenTestDirectives.CHECK_BYTECODE_TEXT)
        registerDirective(CodegenTestDirectives.CHECK_BYTECODE_LISTING)
        // registerDirective(CodegenTestDirectives.CHECK_JVM_FLAGS)
        // registerDirective(CodegenTestDirectives.IGNORE_VALHALLA)
        registerDirective(CodegenTestDirectives.WITH_SIGNATURES)
        registerDirective(CodegenTestDirectives.IGNORE_ANNOTATIONS)
        registerDirective(CodegenTestDirectives.DONT_SORT_DECLARATIONS)
        registerDirective(CodegenTestDirectives.RUN_DEX_CHECKER)
        registerDirective(CodegenTestDirectives.IGNORE_DEXING)
        registerDirective(CodegenTestDirectives.IGNORE_ERRORS)
        registerDirective(CodegenTestDirectives.TREAT_AS_ONE_FILE)
        registerDirective(CodegenTestDirectives.NO_CHECK_LAMBDA_INLINING)
        registerDirective(CodegenTestDirectives.SKIP_INLINE_CHECK_IN)
        registerDirective(CodegenTestDirectives.DUMP_SMAP)
        registerDirective(CodegenTestDirectives.NO_SMAP_DUMP)
        registerDirective(CodegenTestDirectives.SEPARATE_SMAP_DUMPS)
        registerDirective(CodegenTestDirectives.ATTACH_DEBUGGER)
        registerDirective(CodegenTestDirectives.REQUIRES_SEPARATE_PROCESS)
    }
}
