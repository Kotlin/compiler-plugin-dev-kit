package separatecomp.proto

import java.util.Collections
import java.util.WeakHashMap
import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.SessionConfiguration
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.DeclarationCheckers
import org.jetbrains.kotlin.fir.analysis.checkers.declaration.FirFileChecker
import org.jetbrains.kotlin.fir.analysis.extensions.FirAdditionalCheckersExtension
import org.jetbrains.kotlin.fir.declarations.FirFile
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar.ExtensionRegistrarContext
import org.jetbrains.kotlin.fir.extensions.FirFunctionTypeKindExtension
import org.jetbrains.kotlin.fir.extensions.generatedDeclarationsSymbolProvider
import org.jetbrains.kotlin.fir.nullableModuleData
import org.jetbrains.kotlin.fir.resolve.providers.FirCompositeSymbolNamesProvider
import org.jetbrains.kotlin.fir.resolve.providers.FirSymbolNamesProvider
import org.jetbrains.kotlin.fir.resolve.providers.FirSymbolProvider
import org.jetbrains.kotlin.fir.resolve.providers.FirSymbolProviderInternals
import org.jetbrains.kotlin.fir.resolve.providers.impl.FirCachingCompositeSymbolProvider
import org.jetbrains.kotlin.fir.resolve.providers.impl.FirCommonDeclarationsMappingCollectingSymbolProvider
import org.jetbrains.kotlin.fir.resolve.providers.symbolProvider
import org.jetbrains.kotlin.fir.session.StructuredProviders
import org.jetbrains.kotlin.fir.session.structuredProviders
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirPropertySymbol
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

/**
 * Identity-based dedup for fragment dependencies of `kotlin.kmp.separateCompilation` (upstream:
 * KT-77546 / 25-8691174).
 *
 * Every HMPP fragment reads its dependencies in its own library session, while the leaf module
 * re-reads the same jars in the platform library session. Dependency actualization then pairs the
 * two readings of each class and matches their members by signature; two independently deserialized
 * copies never match (AMBIGUOUS_ACTUALS on overloads, "parameter types are different" for members
 * mentioning any dependency class), because each side becomes its own IR object.
 *
 * This plugin makes the two readings one object in two steps, both through public API only - no
 * reflection:
 *
 * 1. Each fragment library session's `StructuredProviders` is replaced, at the first source
 *    session, with one whose dependency list is a single [SharedClassReadingProvider]: its *class*
 *    lookups go straight to the platform library session's provider - the same files, because the
 *    devkit forces the target's classpath onto the root fragment. *Top-level callables* stay on the
 *    fragment's own providers, because the FIR equivalence check that pairs them rejects
 *    same-moduleData declarations, so aliasing them would duplicate every candidate.
 *
 * 2. The collecting provider in each session's provider stack now records `ClassPair(x, x)`
 *    identity pairs for every class lookup, and the actualizer's member matching - which matches
 *    *by name* and treats same-named candidates leniently (`areEnumConstructors` skips the
 *    signature check for enum constructors, and arity is compatible when parameters are a prefix of
 *    the actual's, for default values) - then reports enums with several constructors
 *    (kotlin-compiler's `LanguageFeature`) or prefix-shaped overloads
 *    (`java.lang.Integer.getInteger`) as ambiguous even against themselves. So a no-op file
 *    checker, which runs once every session is wired but before IR conversion, re-registers each
 *    session's composite symbol provider with every stock collecting provider replaced by a fresh
 *    one behind a [ClassLookupBypass]: classes are served by the bypass (which records nothing),
 *    the fresh instance only ever sees top-level callables - which is exactly what fills its
 *    callable map, during `referenceAllCommonDependencies` at IR time - so its `classMapping` stays
 *    empty and dependency classes never enter member matching. Pairs recorded before the swap die
 *    with the replaced instance.
 *
 * The session hook is a no-op [FirFunctionTypeKindExtension], one of the two extension types
 * library sessions admit; its factory is created eagerly in every session. Sessions arrive in a
 * fixed order (the shared session, the module's own library session, one library session per
 * fragment, then the source sessions), and the first source session is configured before any
 * fragment provider list is consulted by `FirAbstractSessionFactory` - that is the patch point.
 *
 * The Kotlin daemon serves many compile tasks of one build concurrently, so all state is
 * per-compilation. A compilation's sessions are created sequentially on the daemon thread that runs
 * the compilation, so the session-creation side keeps its state in a [ThreadLocal], reset when a
 * compilation's shared session (always the first session) appears. The checker side runs with a
 * session at hand, so it looks the state up in [statesBySession].
 */
private class CompilationState {
    val allSessions = mutableListOf<FirSession>()
    var platformLibrarySession: FirSession? = null
    val fragmentLibrarySessions = mutableListOf<FirSession>()
    var patchedThisCompilation = false
    var collectingProvidersPatched = false

    fun onSessionCreated(session: FirSession) {
        if (isSharedDependenciesSession(session)) {
            // A new compiler invocation always starts by creating its shared session first.
            allSessions.clear()
            platformLibrarySession = null
            fragmentLibrarySessions.clear()
            patchedThisCompilation = false
            collectingProvidersPatched = false
        }
        allSessions += session
        when (session.kind) {
            FirSession.Kind.Library ->
                if (session.nullableModuleData == null) {
                    // Library sessions never register module data; the first such session of an
                    // invocation is the module's own (platform/leaf) library session, every later
                    // one
                    // a fragment's.
                    if (platformLibrarySession == null) {
                        platformLibrarySession = session
                    } else {
                        fragmentLibrarySessions += session
                    }
                }
            FirSession.Kind.Source -> patchFragmentSessions()
        }
    }

    private fun isSharedDependenciesSession(session: FirSession): Boolean {
        val name = session.nullableModuleData?.name?.asString() ?: return false
        return "<shared dependencies of" in name
    }

    @OptIn(SessionConfiguration::class)
    private fun patchFragmentSessions() {
        if (patchedThisCompilation) return
        patchedThisCompilation = true
        val platformSession = platformLibrarySession ?: return
        val fragments = fragmentLibrarySessions.toList()
        if (fragments.isEmpty()) return
        val platformProvider = platformSession.symbolProvider
        for (fragment in fragments) {
            val structured = fragment.structuredProviders
            fragment.register(
                StructuredProviders::class,
                StructuredProviders(
                    structured.sourceProviders,
                    structured.incrementalProvider,
                    listOf(
                        SharedClassReadingProvider(
                            fragment,
                            structured.dependencyProviders,
                            platformProvider,
                        ),
                    ),
                    structured.sharedProvider,
                ),
            )
        }
    }

    /**
     * Runs from the first check of the checkers phase, when every session of the compilation
     * (fragments and leaf alike) is fully wired, and before IR conversion starts.
     */
    @OptIn(SessionConfiguration::class)
    fun patchCollectingProviders() {
        if (collectingProvidersPatched) return
        collectingProvidersPatched = true
        for (session in allSessions.toList()) {
            val composite =
                runCatching { session.symbolProvider }.getOrNull()
                    as? FirCachingCompositeSymbolProvider ?: continue
            val hasCollecting =
                composite.providers.any {
                    it is FirCommonDeclarationsMappingCollectingSymbolProvider
                }
            if (!hasCollecting) continue
            session.register(
                FirSymbolProvider::class,
                FirCachingCompositeSymbolProvider(
                    session,
                    composite.providers.flatMap(::splitCollectingProvider),
                    session.generatedDeclarationsSymbolProvider != null,
                ),
            )
        }
    }

    private fun splitCollectingProvider(provider: FirSymbolProvider): List<FirSymbolProvider> =
        when (provider) {
            is FirCommonDeclarationsMappingCollectingSymbolProvider ->
                listOf(
                    ClassLookupBypass(
                        provider.session,
                        provider.platformSymbolProvider,
                        provider.symbolNamesProvider,
                    ),
                    FirCommonDeclarationsMappingCollectingSymbolProvider(
                        provider.session,
                        provider.commonSymbolProvider,
                        provider.platformSymbolProvider,
                    ),
                )
            else -> listOf(provider)
        }
}

private val statesBySession: MutableMap<FirSession, CompilationState> =
    Collections.synchronizedMap(WeakHashMap<FirSession, CompilationState>())

private val currentState: ThreadLocal<CompilationState> =
    ThreadLocal.withInitial(::CompilationState)

private fun stateFor(session: FirSession): CompilationState? = statesBySession[session]

private fun onSessionCreated(session: FirSession) {
    val state = currentState.get()
    state.onSessionCreated(session)
    statesBySession[session] = state
}

/**
 * Serves classes from the platform library session (one shared reading of each jar, including the
 * JDK and builtins the metadata-shaped fragment sessions cannot see) while keeping the fragment's
 * own providers for top-level callables, whose pairing needs two genuinely distinct readings. The
 * names gate covers both, so a class the platform reading serves always passes the composite
 * caches' `mayHave` checks and resolves to the shared platform symbol.
 */
private class SharedClassReadingProvider(
    fragmentSession: FirSession,
    private val fragmentProviders: List<FirSymbolProvider>,
    private val platformProvider: FirSymbolProvider,
) : FirSymbolProvider(fragmentSession) {
    override val symbolNamesProvider: FirSymbolNamesProvider =
        FirCompositeSymbolNamesProvider.fromSymbolProviders(fragmentProviders + platformProvider)

    override fun getClassLikeSymbolByClassId(classId: ClassId): FirClassLikeSymbol<*>? =
        platformProvider.getClassLikeSymbolByClassId(classId)

    @OptIn(FirSymbolProviderInternals::class)
    override fun getTopLevelCallableSymbolsTo(
        destination: MutableList<FirCallableSymbol<*>>,
        packageFqName: FqName,
        name: Name,
    ) {
        fragmentProviders.forEach {
            it.getTopLevelCallableSymbolsTo(destination, packageFqName, name)
        }
    }

    @OptIn(FirSymbolProviderInternals::class)
    override fun getTopLevelFunctionSymbolsTo(
        destination: MutableList<FirNamedFunctionSymbol>,
        packageFqName: FqName,
        name: Name,
    ) {
        fragmentProviders.forEach {
            it.getTopLevelFunctionSymbolsTo(destination, packageFqName, name)
        }
    }

    @OptIn(FirSymbolProviderInternals::class)
    override fun getTopLevelPropertySymbolsTo(
        destination: MutableList<FirPropertySymbol>,
        packageFqName: FqName,
        name: Name,
    ) {
        fragmentProviders.forEach {
            it.getTopLevelPropertySymbolsTo(destination, packageFqName, name)
        }
    }

    override fun hasPackage(fqName: FqName): Boolean =
        platformProvider.hasPackage(fqName) || fragmentProviders.any { it.hasPackage(fqName) }

    @OptIn(FirSymbolProviderInternals::class)
    override fun clearInsignificantCaches() {
        fragmentProviders.forEach { it.clearInsignificantCaches() }
    }
}

/**
 * Serves classes straight from the platform reading without recording anything, and nothing else: a
 * fresh collecting provider sits behind it in the composite to serve top-level callables, so that
 * provider's `classMapping` can never fill. Lookups the platform reading cannot answer fall through
 * to the fresh provider behind, which then only records pairs both of whose sides are null
 * - that is, nothing.
 */
private class ClassLookupBypass(
    session: FirSession,
    private val platformProvider: FirSymbolProvider,
    namesProvider: FirSymbolNamesProvider,
) : FirSymbolProvider(session) {
    override val symbolNamesProvider: FirSymbolNamesProvider = namesProvider

    override fun getClassLikeSymbolByClassId(classId: ClassId): FirClassLikeSymbol<*>? =
        platformProvider.getClassLikeSymbolByClassId(classId)

    @OptIn(FirSymbolProviderInternals::class)
    override fun getTopLevelCallableSymbolsTo(
        destination: MutableList<FirCallableSymbol<*>>,
        packageFqName: FqName,
        name: Name,
    ) {}

    @OptIn(FirSymbolProviderInternals::class)
    override fun getTopLevelFunctionSymbolsTo(
        destination: MutableList<FirNamedFunctionSymbol>,
        packageFqName: FqName,
        name: Name,
    ) {}

    @OptIn(FirSymbolProviderInternals::class)
    override fun getTopLevelPropertySymbolsTo(
        destination: MutableList<FirPropertySymbol>,
        packageFqName: FqName,
        name: Name,
    ) {}

    override fun hasPackage(fqName: FqName): Boolean = platformProvider.hasPackage(fqName)

    @OptIn(FirSymbolProviderInternals::class)
    override fun clearInsignificantCaches() {
        platformProvider.clearInsignificantCaches()
    }
}

class FragmentSessionBootstrapperRegistrar : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() {
        +BootstrappingFunctionTypeKindExtension
        +CollectingProviderPatcherFactory
    }
}

private object BootstrappingFunctionTypeKindExtension : FirFunctionTypeKindExtension.Factory {
    override fun create(session: FirSession): FirFunctionTypeKindExtension {
        onSessionCreated(session)
        return object : FirFunctionTypeKindExtension(session) {
            override fun FirFunctionTypeKindExtension.FunctionTypeKindRegistrar.registerKinds() {}
        }
    }
}

private object CollectingProviderPatcherFactory : FirAdditionalCheckersExtension.Factory {
    override fun create(session: FirSession): FirAdditionalCheckersExtension =
        CollectingProviderPatcherExtension(session)
}

private class CollectingProviderPatcherExtension(session: FirSession) :
    FirAdditionalCheckersExtension(session) {
    override val declarationCheckers: DeclarationCheckers =
        object : DeclarationCheckers() {
            override val fileCheckers: Set<FirFileChecker> = setOf(CollectingProviderPatcherChecker)
        }
}

private object CollectingProviderPatcherChecker : FirFileChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: FirFile) {
        stateFor(context.session)?.patchCollectingProviders()
    }
}
