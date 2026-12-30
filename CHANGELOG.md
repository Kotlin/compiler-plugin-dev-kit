# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

> **On ABI breaks in the `compiler-plugin-*` libraries.**
> A compiler plugin embeds the `compiler-plugin-*` artifacts of the DevKit version that built it, so ABI changes
> in those artifacts don't affect it. A published **compiler library** doesn't embed dependencies, so ABI changes do
> affect it.

## [Unreleased]

### Added

- The published `-sources` jar now contains the sources of every version: the first registered version's sources and
  the entry-point sources at the root of the jar, and each version's sources under
  `META-INF/kotlin/plugin/<classloader-id>/versions/`. A consumer that resolves sources with the compiler-version
  attribute gets a version-matched sources jar through the same artifact transform as the classes, with each source
  at the path of the class it belongs to.

### Changed

- KGP's automatic `kotlinMultiplatform` publication can no longer be created at all: the DevKit sets
  `kotlin.internal.mpp.createDefaultMultiplatformPublications` before it applies `kotlin("multiplatform")`
  itself, so KGP never reads the property unset, however early `maven-publish` applies. A build whose
  script applies `kotlin("multiplatform")` before the DevKit plugin while `maven-publish` is already
  applied — the settings plugin's testkit applies it to every project — is the one exception: KGP
  creates its publication before the DevKit applies, and the DevKit removes it, with a warning,
  because tools that inspect publications when they are created see the removed one. Such a build
  must list the DevKit plugin first.

### Removed

- The version-suffixed publications, for example `compiler-plugin-runtime-k2220_beta1` (#92). Each DevKit module now
  publishes one un-suffixed publication, named after the project. Consumers of the suffixed coordinates must switch
  to the un-suffixed ones, which now contain the classes; published POMs declare project dependencies in the
  un-suffixed coordinates too.
- KGP's root multiplatform publication and its `metadataApiElements` variant: a KMP consumer can no longer resolve
  the DevKit artifacts from a `common` source set, and must resolve from a JVM or a DevKit target, as the DevKit's
  own consumer flow does. `kotlin-tooling-metadata.json` is no longer published.

### Fixed

- Fresh builds with configuration cache enabled failed because dependencies were processed too eagerly. Such processing
  happens at task runtime now. This issue only affected builds where a compiler plugin embedded a locally-built library.
- Libraries named `kotlin-stdlib` that weren't actually `org.jetbrains.kotlin:kotlin-stdlib` were incorrectly absent
  from plugin embedded dependencies. Now only the real `kotlin-stdlib` is excluded.
- The plain jar of every DevKit module is the multi-version jar with the classes of every supported Kotlin version,
  so non-Gradle consumers — Maven, IDEs, plain classpaths — resolve a working jar instead of a near-empty
  multiplatform metadata jar (#100). The jar name now matches the published Gradle Module Metadata, which could
  never be fixed by unsetting the version suffix on KGP's publication: the metadata jar then collided with the plugin
  jar in Gradle's artifact cache and broke hot reloading. The DevKit owns the publication now, so both jars are one.

## [0.2.3] - 2026-12-17

### Deprecated
- `addOverlayAndDependencies`, in favor of an overload that's more usable with `ClassLoader`s.

### Fixed
- Plugin loading on Windows

## [0.2.2] - 2026-12-17

### Added

- Backported `PluginTypeResolver`
- Compatibility for `DeclarationGenerationContext.typeResolver`, returning `null` on older versions
- `useSimplifiedSourceSetLayout()`, for a flatter directory structure (#50).
- `useLatestBootstrap(count)` adds the `count` newest bootstrap builds of the newest base version. The
  `useLatestBootstrap` property accepts the count as a number, and the DevKit's runtime libraries now register up to the
  last 5 bootstrap builds.
- Compatibility for `AbstractPredicate.matching` (as `matchingCompat`), and backport `DeclarationType` (with no-op
  `matches`) (#159).

### Fixed

- DevKit-based compiler plugins no longer need to run in a `URLClassLoader` nor a `ClassLoader` with a `getUrls` method.
  This is primarily to support IntelliJ's Bazel setup (#159). This should also fix an issue where a
  locally-developed-plugin running in IDE without KEFS errors due to mismatched caching.

## [0.2.1] - 2026-12-14

### Added

- Backported `FirTypeRef.toRegularClassSymbol`

### Fixed

- Box codegen test bases no longer fail on Kotlin `2.5.20-dev-7612`+ with `Unexpected test type: codegen/box` (#157).

## [0.2.0] - 2026-12-04

### Added

- The DevKit supports newly released Kotlin versions, including `2.5.0`, and `dev` builds up to `2.5.20-dev-7220`.
- The DevKit supports Kotlin 2.2.0+ and IDE 2025.1+, including backported declarations:
    - `SessionHolder` and `ScopeAndSessionHolder` interfaces, with `fullyExpandedType` contextual overloads
    - `K1Deprecation` and `DirectDeclarationAccess` opt-in annotations
    - `KtDiagnosticsContainer`, `KtDiagnosticFactory` overloads, and `KtDiagnosticFactoryToRendererMap`
    - `context` and `contextOf` stdlib functions
    - `DiagnosticReporter.reportOn` contextual overloads
    - Compatibility subtypes of `FirDeclarationChecker` and `FirTypeChecker`, to consistently use contextual `check`
      method
    - No-op versions of `TagsGeneratorChecker` and `FirInferenceLogger`
    - `SpecHelpersSourceFilesProvider` constructor without `baseDir`
    - `TestPhase` type alias
- A [multiversioning guide](./docs/multiversioning/0-multiversioning.md)
- `pluginId`, `classLoaderId`, and `generatedClassesPackage` properties to replace the all-encompassing `pluginPackage`.
    - Using `classLoaderId` allows cross-plugin interaction (#66)!
- Backported `DeclarationFinder` to pre-2.3.20, with convenience *properties* `finderForBuiltins` and `finderForSource`,
  and compatibility methods `finderForBuiltinsCompat` and `finderForSourceCompat` that closely match the API (#108)
    - This does not backport the IC semantics, though. #141 tracks such future work
- `FirAnnotation.get*Argument` contextual overloads pre-2.4.0 (#120):
    - `getBooleanArgument`
    - `getStringArgument`
    - `getStringArrayArgument`
    - `getKClassArgument`
- Compatibility typealiases for positioning strategy classes that were renamed in `2.5.20-dev-6566`:
  `AbstractSourceElementPositioningStrategy`, `SourceElementPositioningStrategy` and
  `SourceElementPositioningStrategies`, and backports of the new names `PositioningStrategyKind` and
  `PositioningStrategyKinds` (#130).
- `IrDiagnosticReporter.atCompat` with a `sourceElement` parameter (#133)
- An `IrDiagnosticContext` alias in `org.jetbrains.kotlin.compiler.plugin.devkit`, resolving to
  `KtDiagnosticReporterWithContext.DiagnosticContextImpl` pre-2.4.0, and `IrDiagnosticReporter.IrDiagnosticContext` in
  2.4.0+
- Backported `psiType`-less declarations to pre-`2.5.20-dev-5653`:
    - `KtDiagnosticFactory<n>`
    - `warning<n>` and `error<n>` (`strongWarning<n>` to come in #140)
    - `DiagnosticFactory<n>DelegateProvider`
- Forward-ported `psiType` declarations to post-`2.5.20-dev-5653`, with apt deprecations:
    - `KtDiagnosticFactory<n>`
    - `DiagnosticFactory<n>DelegateProvider`
- Backported `MessageCollectorAccess` (#104) and `ClassIdBasedLocality` so they can be used for opt-ins on all versions
- Backported `withSession`
- `delegatingDiagnosticReporter` for filtering or modifying diagnostics across versions
- Compatibility typealiases for `ConeTypeParameterLookupTag`, and `ConeTypeParameterLookupTag.symbolCompat` for its
  `symbol` property
- `AfterAnalysisCheckerCompat`, providing `check(thereWereFailures: Boolean) on all platforms`
- Compatibility typealias for `TestFailureSuppressor`, and backported `TestFailureSuppressorBySingleDirective` and
  `SimpleTestFailureSuppressor`
- Backport `setupJvmPipelineSteps`
- Backport `TestInfrastructureException`, `checkTestInfrastructure`, `testInfraError`
- Backport `FirDistinctSourceElementsHandler` (as a no-op)
- Backport `NoIrCompilationErrorsHandler`, a typealias to `NoFir2IrCompilationErrorsHandler`
- Backport `JvmCodegenDirectives`, passing through to `CodegenTestDirectives`.
- Forward-port `LibraryProvider` test service (as a no-op)
- Backport `commonConfigurationForJsTest` and `setUpDefaultDirectivesForJsBoxTest`
- Backport `KtSourceElementOffsetStrategy` and `fakeElement`.
- `fakeElementCompat` and `pluginGenerated` overloads taking the compiler's `KtSourceElementOffsetStrategy`.

### Deprecated

- `pluginPackage`, which is now split into `pluginId`, `classLoaderId`, and `generatedClassesPackage`.
- `afterAnalysisChecker`. It always ignored its `directives` parameter, and provided `TestServices` as a context. Both
  are very weird choices. Use `AfterAnalysisCheckerCompat` instead
- `useFailureSuppressorsCompat` was too permissive: it accepted any `ServicesAndDirectivesContainer`. It's now
  deprecated, with an overload taking `TestFailureSuppressor` as a replacement
- Test compatibility functions were deprecated, in favor of using a direct backport (i.e. having the declaration in its
  package):
    - `setupJvmPipelineSteps`
    - `TestInfrastructureException`, `checkTestInfrastructure`, `testInfraError`
    - `FirDistinctSourceElementsHandler`
    - `NoIrCompilationErrorsHandlerCompat`
    - `JvmCodegenDirectivesCompat`
    - `libraryProviderCtor`
    - `commonConfigurationForJsTestCompat` and `setUpDefaultDirectivesForJsBoxTestCompat`
- `fakeElementCompat`, in favor of a new overload taking the compiler's `KtSourceElementOffsetStrategy`. The function
  remains binary-compatible and source-compatible
- The devkit's `KtSourceElementOffsetStrategy` copy, in favor of the compiler's class

### Fixed

- IDE sync improvements:
    - The DevKit now registers the IDE import dependency resolvers once for each project, not once for each target. The
      duplicate registrations slowed IDE sync.
    - IDE import's knowledge a local compiler library is faster and never stale. Previously, the information was read
      from the JAR of the compiler library, without declaring an explicit dependency on it. Now, the information is
      provided using an extra (local-only) artifact that IDE import explicitly depends on.
    - The POM of `kotlin-compiler-tests-for-ide` declares unpublished test framework modules (which it embeds anyway).
      These missing modules slowed down IDE dependency resolution, so the DevKit now excludes them (#121).

## [0.1.0] - 2026-11-20

### Added

- The DevKit is now available on the Gradle Plugin Portal and on Maven Central (#103).
- Backported compiler declarations:
    - `IrAnnotation` and its builder (pre-`2.3.20`)
    - `FirNamedFunction` and its builder (pre-`2.3.20`)
    - `KtDiagnosticWithSource` (pre-`2.2.20-Beta1`)
    - `getContainingClass*` utilities (pre-`2.3.0`)
    - contextual overloads of the `toSymbol` utilities (pre-`2.3.0`)
    - `mainFirFilesByTestFileCompat` for the `mainFirFiles` rename in `2.3.20`
- In IDE import, a local **compiler library** now resolves as the set of source-sets visible for the current version.
  This matches the declarations visible during compilation.
- The DevKit now supports newly released Kotlin and IDE versions: Kotlin `2.5.0-RC`, IntelliJ IDEA `2026.2.5` and
  `2026.3.1.1`, the newest Android Studio builds, and `dev` builds up to `2.5.20-dev-5013`.

### Changed

- Compatibility declarations that aren't `expect`/`actual` moved from the version-specific source sets of
  `compiler-plugin-runtime` and `compiler-plugin-test` into the new `compiler-plugin-runtime-compat` and
  `compiler-plugin-test-compat` modules (and declared as `api` dependencies). This is a refactoring change, so
  ABI-compatibility is preserved.
- Test data libraries (`testDataLibraries`) now resolve their dependencies transitively by default (#102). The DevKit
  excludes the Kotlin test artifacts, like `kotlin-test`, `kotlin-reflect`, and the stdlib variants, from every test
  data library.
- Additional files are now excluded in FIR dumps pre-`2.3.20`. This removes redundant information, and makes it more
  likely that the dumps match. You may need to update FIR dumps for that version range.

### Fixed

- A local project that depends on another local compiler plugin no longer resolves the other plugin's entry point into
  its own dependencies.
- The plugin manifest no longer sets `Kotlin-Compiler-Plugin-Since-Build` to the string `null` when `ideaSinceBuild`
  isn't configured.
- The functional-test setup of `gradle-plugin` now registers plugin dependencies declared in the same build and in the
  root build, not only in included builds (#105).

[Unreleased]: https://github.com/Kotlin/compiler-plugin-dev-kit/compare/v0.2.3...HEAD
[0.2.3]: https://github.com/Kotlin/compiler-plugin-dev-kit/compare/v0.2.2...v0.2.3
[0.2.2]: https://github.com/Kotlin/compiler-plugin-dev-kit/compare/v0.2.1...v0.2.2
[0.2.1]: https://github.com/Kotlin/compiler-plugin-dev-kit/compare/v0.2.0...v0.2.1
[0.2.0]: https://github.com/Kotlin/compiler-plugin-dev-kit/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/Kotlin/compiler-plugin-dev-kit/compare/v0.0.4-dev-377...v0.1.0
