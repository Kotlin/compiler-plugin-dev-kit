/*
 * Copyright 2010-2022 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.compiler.plugin.devkit.handlers

import com.intellij.openapi.util.TextRange
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty
import org.jetbrains.kotlin.KtSourceElement
import org.jetbrains.kotlin.KtSourceElementKind
import org.jetbrains.kotlin.cli.common.fir.SequentialPositionFinder
import org.jetbrains.kotlin.compiler.plugin.devkit.DisableFirDumpHandlerContainer
import org.jetbrains.kotlin.compiler.plugin.devkit.TestDumpDirectives
import org.jetbrains.kotlin.compiler.plugin.devkit.addKmpCompilationTagsCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.additionalAfterAnalysisCheckersCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.allowedKindsForDebugInfoCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.assertEqualsToDump
import org.jetbrains.kotlin.compiler.plugin.devkit.createDebugDiagnosticConsumerCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.createDiagnosticWithParameters1Compat
import org.jetbrains.kotlin.compiler.plugin.devkit.createSimpleDiagnosticCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.findSelectorOfQualifiedExpressionCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.forceRenderArgumentsDirectiveCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.getClassifiedDumpFile
import org.jetbrains.kotlin.compiler.plugin.devkit.hasCsrInsteadOfImportCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.hasCsrMightBeUsedCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.isExtraDebugInfoKindCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.isLambdaArgumentOrBlockCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.isQualifiedAccessExpressionCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.mainFirFilesByTestFileCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.operatorSignIfBinaryCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.parentAsSourceElementCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.renderCallableOwnerCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.renderMessageCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.textRangesCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.toCompilerMessageSeverityCompat
import org.jetbrains.kotlin.compiler.plugin.devkit.typeOperatorCallNonFatalDiagnosticsCompat
import org.jetbrains.kotlin.diagnostics.KtDiagnostic
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory0
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactoryToRendererMap
import org.jetbrains.kotlin.diagnostics.KtDiagnosticRenderers.TO_STRING
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.PositioningStrategyKinds
import org.jetbrains.kotlin.diagnostics.Severity
import org.jetbrains.kotlin.diagnostics.rendering.BaseDiagnosticRendererFactory
import org.jetbrains.kotlin.fir.FirElement
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.diagnostics.FirErrors
import org.jetbrains.kotlin.fir.declarations.*
import org.jetbrains.kotlin.fir.diagnostics.ConeDiagnostic
import org.jetbrains.kotlin.fir.expressions.*
import org.jetbrains.kotlin.fir.references.FirNamedReference
import org.jetbrains.kotlin.fir.references.FirResolvedNamedReference
import org.jetbrains.kotlin.fir.references.toResolvedCallableSymbol
import org.jetbrains.kotlin.fir.renderForDebugInfo
import org.jetbrains.kotlin.fir.symbols.FirBasedSymbol
import org.jetbrains.kotlin.fir.symbols.SymbolInternals
import org.jetbrains.kotlin.fir.symbols.impl.FirCallableSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirFunctionSymbol
import org.jetbrains.kotlin.fir.types.*
import org.jetbrains.kotlin.fir.visitors.FirDefaultVisitorVoid
import org.jetbrains.kotlin.name.FqNameUnsafe
import org.jetbrains.kotlin.platform.isCommon
import org.jetbrains.kotlin.platform.isJs
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.platform.konan.isNative
import org.jetbrains.kotlin.test.Constructor
import org.jetbrains.kotlin.test.FirParser
import org.jetbrains.kotlin.test.directives.AdditionalFilesDirectives
import org.jetbrains.kotlin.test.directives.DiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.FirDiagnosticsDirectives
import org.jetbrains.kotlin.test.directives.LanguageSettingsDirectives
import org.jetbrains.kotlin.test.directives.model.DirectivesContainer
import org.jetbrains.kotlin.test.directives.model.SimpleDirective
import org.jetbrains.kotlin.test.directives.model.singleValue
import org.jetbrains.kotlin.test.frontend.fir.FirOutputArtifact
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirAnalysisHandler
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDiagnosticCodeMetaInfo
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirDiagnosticCollectorService
import org.jetbrains.kotlin.test.frontend.fir.handlers.FirMetaInfoUtils
import org.jetbrains.kotlin.test.frontend.fir.handlers.KmpCompilationMode
import org.jetbrains.kotlin.test.frontend.fir.handlers.PsiLightTreeMetaInfoProcessor
import org.jetbrains.kotlin.test.frontend.fir.handlers.firDiagnosticCollectorService
import org.jetbrains.kotlin.test.model.AfterAnalysisChecker
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.*
import org.jetbrains.kotlin.test.utils.MultiModuleInfoDumper
import org.jetbrains.kotlin.util.OperatorNameConventions
import org.jetbrains.kotlin.util.capitalizeDecapitalize.toLowerCaseAsciiOnly
import org.jetbrains.kotlin.utils.DummyDelegate

public class FullDiagnosticsRenderer(
    private val directive: SimpleDirective,
    private val dumpExtension: String,
    // The frontend's .diag.txt is shared with the RENDER_ALL_DIAGNOSTICS_FULL_TEXT flow: the
    // upstream backend handlers write the same file through HandlerUtils.checkFullDiagnosticRender,
    // so under that directive this renderer neither writes nor asserts it. The IR handler's
    // .ir.diag.txt has no such co-writer and keeps upstream's narrower waiver, where
    // RENDER_ALL_DIAGNOSTICS_FULL_TEXT lifts only the assertion of an empty dump
    private val sharedWithBackendRenderAllDump: Boolean,
) {
    private val dumper: MultiModuleInfoDumper =
        MultiModuleInfoDumper(moduleHeaderTemplate = "// -- Module: <%s> --")

    public fun assertCollectedDiagnostics(testServices: TestServices, expectedExtension: String) {
        val directives = testServices.moduleStructure.allDirectives
        if (
            sharedWithBackendRenderAllDump &&
                DiagnosticsDirectives.RENDER_ALL_DIAGNOSTICS_FULL_TEXT in directives
        )
            return
        if (FirDiagnosticsDirectives.USE_LATEST_LANGUAGE_VERSION in directives) return
        if (
            !sharedWithBackendRenderAllDump &&
                DiagnosticsDirectives.RENDER_ALL_DIAGNOSTICS_FULL_TEXT in directives &&
                dumper.isEmpty()
        )
            return

        // CHANGED: upstream requires the dump file to be absent when the directive is missing and
        // skips the assertion entirely when its own DUMP_CLASSIFIER directive is set; the DevKit
        // routes the dump through the classified-dump mechanism instead, where asserting a null
        // dump is the classified form of the "file must not exist" check
        testServices.assertions.assertEqualsToDump(
            testServices.moduleStructure,
            expectedExtension,
            if (dumper.isEmpty()) null else dumper.generateResultingDump(),
        )
    }

    public fun storeFullDiagnosticRender(
        module: TestModule,
        diagnostics: List<KtDiagnostic>,
        file: TestFile,
        testServices: TestServices,
    ) {
        if (
            sharedWithBackendRenderAllDump &&
                DiagnosticsDirectives.RENDER_ALL_DIAGNOSTICS_FULL_TEXT in module.directives
        )
            return
        // CHANGED: unlike upstream, an existing classified dump file alone enables the render, so
        // per-version golden files work without the directive (same auto-enable as the
        // BackportedFirDumpHandler)
        val isFullDiagnosticsEnabled =
            directive in module.directives ||
                testServices.moduleStructure.getClassifiedDumpFile(dumpExtension).exists()
        if (!isFullDiagnosticsEnabled) return
        if (diagnostics.isEmpty()) return

        class DiagnosticData(
            val textRanges: List<TextRange>,
            val severity: String,
            val message: String,
        )

        val reportedDiagnostics =
            diagnostics
                .map {
                    DiagnosticData(
                        textRanges = it.textRangesCompat(),
                        severity =
                            it.severity
                                .toCompilerMessageSeverityCompat()
                                .toString()
                                .toLowerCaseAsciiOnly(),
                        message = it.renderMessageCompat(),
                    )
                }
                .sortedWith(
                    compareBy<DiagnosticData> { it.textRanges.first().startOffset }
                        .thenBy { it.message },
                )

        val rendered =
            testServices.sourceFileProvider
                .getContentOfSourceFile(file)
                .byteInputStream()
                .reader()
                .use {
                    val finder = SequentialPositionFinder(it)
                    reportedDiagnostics.joinToString(separator = "\n\n") { diagnostic ->
                        val position =
                            finder.findNextPosition(
                                diagnostic.textRanges.first().startOffset,
                                withLineContents = false,
                            )
                        "/${file.name}:${position.line}:${position.column}: ${diagnostic.severity}: ${diagnostic.message}"
                    }
                }

        dumper.builderForModule(module).appendLine(rendered)
    }
}

@OptIn(SymbolInternals::class)
public class BackportedFirDiagnosticsHandler(testServices: TestServices) :
    FirAnalysisHandler(testServices) {
    private val globalMetadataInfoHandler: GlobalMetadataInfoHandler
        get() = testServices.globalMetadataInfoHandler

    private val diagnosticsService: DiagnosticsService
        get() = testServices.diagnosticsService

    override val directiveContainers: List<DirectivesContainer>
        get() =
            listOf(
                DiagnosticsDirectives,
                FirDiagnosticsDirectives,
                TestDumpDirectives,
                DisableFirDumpHandlerContainer,
            )

    override val additionalServices: List<ServiceRegistrationData> =
        listOf(service(::DiagnosticsService), service(::FirDiagnosticCollectorService))

    override val additionalAfterAnalysisCheckers: List<Constructor<AfterAnalysisChecker>>
        get() = additionalAfterAnalysisCheckersCompat

    private val fullDiagnosticsRenderer =
        FullDiagnosticsRenderer(
            DiagnosticsDirectives.RENDER_DIAGNOSTICS_FULL_TEXT,
            ".diag.txt",
            sharedWithBackendRenderAllDump = true,
        )

    override fun processAfterAllModules(someAssertionWasFailed: Boolean) {
        fullDiagnosticsRenderer.assertCollectedDiagnostics(testServices, ".diag.txt")
    }

    override fun processModule(module: TestModule, info: FirOutputArtifact) {
        val frontendDiagnosticsPerFile =
            testServices.firDiagnosticCollectorService.getFrontendDiagnosticsForModule(info)

        for (part in info.partsForDependsOnModules) {
            val currentModule = part.module
            val lightTreeComparingModeEnabled =
                FirDiagnosticsDirectives.COMPARE_WITH_LIGHT_TREE in currentModule.directives
            val lightTreeEnabled =
                currentModule.directives.singleValue(FirDiagnosticsDirectives.FIR_PARSER) ==
                    FirParser.LightTree
            val forceRenderArguments =
                forceRenderArgumentsDirectiveCompat in currentModule.directives

            for (file in currentModule.files) {
                val firFile = info.mainFirFilesByTestFileCompat[file] ?: continue
                var diagnostics = frontendDiagnosticsPerFile[firFile]
                if (AdditionalFilesDirectives.CHECK_TYPE in currentModule.directives) {
                    diagnostics = diagnostics.filter {
                        it.diagnostic.factory.name !=
                            FirErrors.UNDERSCORE_USAGE_WITHOUT_BACKTICKS.name
                    }
                }
                if (LanguageSettingsDirectives.API_VERSION in currentModule.directives) {
                    diagnostics = diagnostics.filter {
                        it.diagnostic.factory.name != FirErrors.NEWER_VERSION_IN_SINCE_KOTLIN.name
                    }
                }
                val diagnosticsMetadataInfos =
                    diagnostics.groupBy({ it.kmpCompilationMode }, { it.diagnostic }).flatMap {
                        (kmpCompilation, diagnostics) ->
                        diagnostics.diagnosticCodeMetaInfos(
                            currentModule,
                            file,
                            diagnosticsService,
                            globalMetadataInfoHandler,
                            lightTreeEnabled,
                            lightTreeComparingModeEnabled,
                            forceRenderArguments,
                            kmpCompilation,
                        )
                    }
                globalMetadataInfoHandler.addMetadataInfosForFile(file, diagnosticsMetadataInfos)
                collectDebugInfoDiagnostics(
                    currentModule,
                    file,
                    firFile,
                    lightTreeEnabled,
                    lightTreeComparingModeEnabled,
                )
                fullDiagnosticsRenderer.storeFullDiagnosticRender(
                    module,
                    diagnostics.map { it.diagnostic },
                    file,
                    testServices,
                )
            }
        }
    }

    private fun collectDebugInfoDiagnostics(
        module: TestModule,
        testFile: TestFile,
        firFile: FirFile,
        lightTreeEnabled: Boolean,
        lightTreeComparingModeEnabled: Boolean,
    ) {
        val result = mutableListOf<KtDiagnostic>()

        val diagnosedRangesToDiagnosticNames =
            globalMetadataInfoHandler
                .getExistingMetaInfosForFile(testFile)
                .groupBy(keySelector = { it.start..it.end }, valueTransform = { it.tag })
                .mapValues { (_, value) -> value.toSet() }

        val consumer =
            createDebugDiagnosticConsumerCompat(firFile, result, diagnosedRangesToDiagnosticNames)
        val shouldRenderDynamic = DiagnosticsDirectives.MARK_DYNAMIC_CALLS in module.directives

        object : FirDefaultVisitorVoid() {
                override fun visitElement(element: FirElement) {
                    if (element is FirExpression) {
                        consumer.reportExpressionTypeDiagnostic(element)
                    }

                    if (element is FirPropertyAccessExpression) {
                        reportCSRMightBeUsed(element, element.nonFatalDiagnostics)
                    }

                    if (element is FirResolvedQualifier) {
                        reportCSRMightBeUsed(element, element.nonFatalDiagnostics)
                    }

                    if (element is FirTypeOperatorCall) {
                        if (
                            element
                                .typeOperatorCallNonFatalDiagnosticsCompat()
                                .hasCsrMightBeUsedCompat()
                        ) {
                            consumer.report(
                                KtDebugInfoDiagnostics.CSR_MIGHT_BE_USED,
                                element.conversionTypeRef.source,
                            )
                        }

                        if (
                            element
                                .typeOperatorCallNonFatalDiagnosticsCompat()
                                .hasCsrInsteadOfImportCompat()
                        ) {
                            consumer.report(
                                KtDebugInfoDiagnostics.CSR_MIGHT_BE_USED_INSTEAD_OF_IMPORT,
                                element.conversionTypeRef.source,
                            )
                        }
                    }

                    if (shouldRenderDynamic && element is FirResolvable) {
                        reportDynamic(element)
                    }
                    if (element is FirSmartCastExpression) {
                        element.originalExpression.acceptChildren(this)
                    } else {
                        element.acceptChildren(this)
                    }
                }

                private fun reportCSRMightBeUsed(
                    element: FirExpression,
                    nonFatalDiagnostics: List<ConeDiagnostic>,
                ) {
                    if (nonFatalDiagnostics.hasCsrMightBeUsedCompat()) {
                        consumer.report(KtDebugInfoDiagnostics.CSR_MIGHT_BE_USED, element.source)
                    }

                    if (nonFatalDiagnostics.hasCsrInsteadOfImportCompat()) {
                        consumer.report(
                            KtDebugInfoDiagnostics.CSR_MIGHT_BE_USED_INSTEAD_OF_IMPORT,
                            element.source,
                        )
                    }
                }

                private fun reportDynamic(element: FirResolvable) {
                    val calleeDeclaration =
                        element.calleeReference.toResolvedCallableSymbol() ?: return
                    val isInvokeCallWithDynamicReceiver =
                        calleeDeclaration.name == OperatorNameConventions.INVOKE &&
                            element is FirQualifiedAccessExpression &&
                            element.dispatchReceiver
                                ?.resolvedType
                                ?.isFunctionTypeWithDynamicReceiver(firFile.moduleData.session) ==
                                true

                    if (
                        calleeDeclaration.origin !is FirDeclarationOrigin.DynamicScope &&
                            !isInvokeCallWithDynamicReceiver
                    ) {
                        return
                    }

                    val source = element.calleeReference.source

                    // Unfortunately I had to repeat positioning strategy logic here
                    // (we need to check diagnostic range before applying it)
                    val target =
                        when (calleeDeclaration.name) {
                            OperatorNameConventions.INVOKE ->
                                when {
                                    isInvokeCallWithDynamicReceiver -> source
                                    else ->
                                        source?.parentAsSourceElementCompat(
                                            firFile.moduleData.session,
                                        ) ?: source
                                }
                            in OperatorNameConventions.ALL_BINARY_OPERATION_NAMES,
                            in OperatorNameConventions.UNARY_OPERATION_NAMES,
                            in OperatorNameConventions.ASSIGNMENT_OPERATIONS,
                            OperatorNameConventions.GET,
                            OperatorNameConventions.SET -> {
                                source?.operatorSignIfBinaryCompat(firFile.moduleData.session)
                                    ?: source
                            }
                            else -> {
                                source
                            }
                        }

                    consumer.reportDynamicDiagnostic(target)
                }

                override fun visitFunctionCall(functionCall: FirFunctionCall) {
                    val reference = functionCall.calleeReference
                    consumer.reportCallDiagnostic(functionCall, reference)
                    consumer.reportContainingClassDiagnostic(functionCall, reference)

                    super.visitFunctionCall(functionCall)
                }

                override fun visitSafeCallExpression(safeCallExpression: FirSafeCallExpression) {
                    val selector = safeCallExpression.selector
                    if (selector is FirQualifiedAccessExpression) {
                        val reference = selector.calleeReference as FirNamedReference
                        consumer.reportCallDiagnostic(safeCallExpression, reference)
                        consumer.reportContainingClassDiagnostic(safeCallExpression, reference)
                    }

                    super.visitSafeCallExpression(safeCallExpression)
                }

                override fun visitPropertyAccessExpression(
                    propertyAccessExpression: FirPropertyAccessExpression,
                ) {
                    // CHANGED: 2.2.0-dev-6100 (the branch point of every registered ij251 build)
                    // widened
                    // FirPropertyAccessExpression.calleeReference to FirReference; this is
                    // upstream's own
                    // 2.2.0-dev-6100 shape and a provable no-op everywhere else, where the property
                    // is
                    // already typed FirNamedReference
                    val reference = propertyAccessExpression.calleeReference
                    if (reference is FirNamedReference) {
                        consumer.reportContainingClassDiagnostic(
                            propertyAccessExpression,
                            reference,
                        )
                    }

                    super.visitPropertyAccessExpression(propertyAccessExpression)
                }

                override fun visitDelegatedConstructorCall(
                    delegatedConstructorCall: FirDelegatedConstructorCall,
                ) {
                    val reference = delegatedConstructorCall.calleeReference as FirNamedReference
                    consumer.reportContainingClassDiagnostic(delegatedConstructorCall, reference)

                    super.visitDelegatedConstructorCall(delegatedConstructorCall)
                }
            }
            .let(firFile::accept)

        val codeMetaInfos = result.flatMap { diagnostic ->
            diagnostic.toMetaInfos(
                module,
                testFile,
                globalMetadataInfoHandler,
                lightTreeEnabled,
                lightTreeComparingModeEnabled,
                forceRenderArguments = true,
            )
        }

        globalMetadataInfoHandler.addMetadataInfosForFile(testFile, codeMetaInfos)
    }

    private fun DebugDiagnosticConsumer.reportExpressionTypeDiagnostic(element: FirExpression) {
        report(KtDebugInfoDiagnostics.EXPRESSION_TYPE, element) {
            element.resolvedType.renderForDebugInfo()
        }
    }

    private fun DebugDiagnosticConsumer.reportCallDiagnostic(
        element: FirElement,
        reference: FirNamedReference,
    ) {
        report(KtDebugInfoDiagnostics.CALL, element) {
            val resolvedSymbol = (reference as? FirResolvedNamedReference)?.resolvedSymbol
            val fqName = resolvedSymbol?.fqNameUnsafe()
            renderCallInfo(fqName, getTypeOfCall(reference, resolvedSymbol))
        }
    }

    private fun DebugDiagnosticConsumer.reportContainingClassDiagnostic(
        element: FirElement,
        reference: FirNamedReference,
    ) {
        report(KtDebugInfoDiagnostics.CALLABLE_OWNER, element) {
            val resolvedSymbol = (reference as? FirResolvedNamedReference)?.resolvedSymbol
            val callable = resolvedSymbol?.fir as? FirCallableDeclaration ?: return@report ""
            renderCallableOwnerCompat(callable)
        }
    }

    private fun DebugDiagnosticConsumer.reportDynamicDiagnostic(sourceElement: KtSourceElement?) {
        report(KtDebugInfoDiagnostics.DYNAMIC, sourceElement)
    }

    private fun getTypeOfCall(
        reference: FirNamedReference,
        resolvedSymbol: FirBasedSymbol<*>?,
    ): String {
        if (resolvedSymbol == null) return TypeOfCall.UNRESOLVED.nameToRender

        if (
            (resolvedSymbol as? FirFunctionSymbol)?.callableId?.callableName ==
                OperatorNameConventions.INVOKE && reference.name != OperatorNameConventions.INVOKE
        ) {
            return TypeOfCall.VARIABLE_THROUGH_INVOKE.nameToRender
        }

        return when (val fir = resolvedSymbol.fir) {
            is FirProperty -> {
                TypeOfCall.PROPERTY_GETTER.nameToRender
            }
            is FirFunction ->
                buildString {
                    if (fir.status.isInline) append("inline ")
                    if (fir.status.isInfix) append("infix ")
                    if (fir.status.isOperator) append("operator ")
                    if (fir.receiverParameter != null) append("extension ")
                    append(TypeOfCall.FUNCTION.nameToRender)
                }
            else -> TypeOfCall.OTHER.nameToRender
        }
    }

    private fun FirBasedSymbol<*>.fqNameUnsafe(): FqNameUnsafe? =
        when (this) {
            is FirClassLikeSymbol<*> -> classId.asSingleFqName().toUnsafe()
            is FirCallableSymbol<*> -> callableId?.asFqNameForDebugInfo()?.toUnsafe()
            else -> null
        }
}

public fun List<KtDiagnostic>.diagnosticCodeMetaInfos(
    module: TestModule,
    file: TestFile,
    diagnosticsService: DiagnosticsService,
    globalMetadataInfoHandler: GlobalMetadataInfoHandler,
    lightTreeEnabled: Boolean,
    lightTreeComparingModeEnabled: Boolean,
    forceRenderArguments: Boolean = false,
    kmpCompilationMode: KmpCompilationMode? = null,
): List<FirDiagnosticCodeMetaInfo> = flatMap { diagnostic ->
    if (
        !diagnosticsService.shouldRenderDiagnostic(
            module,
            diagnostic.factory.name,
            diagnostic.severity,
        )
    )
        return@flatMap emptyList()
    diagnostic.toMetaInfos(
        module,
        file,
        globalMetadataInfoHandler,
        lightTreeEnabled,
        lightTreeComparingModeEnabled,
        forceRenderArguments,
        kmpCompilationMode,
    )
}

private fun ConeKotlinType.isFunctionTypeWithDynamicReceiver(session: FirSession): Boolean {
    val hasExplicitDynamicReceiver = receiverType(session) is ConeDynamicType
    val hasImplicitDynamicReceiver =
        isExtensionFunctionType && this.typeArguments.firstOrNull()?.type is ConeDynamicType
    return hasExplicitDynamicReceiver || hasImplicitDynamicReceiver
}

// CHANGED: Renderers.renderCallInfo and checkers.utils.TypeOfCall were removed from the newest
// compilers; copied self-contained from 2.5.0 (byte-identical output)
private enum class TypeOfCall(val nameToRender: String) {
    VARIABLE_THROUGH_INVOKE("variable&invoke"),
    PROPERTY_GETTER("variable"),
    FUNCTION("function"),
    UNRESOLVED("unresolved"),
    OTHER("other"),
}

private fun renderCallInfo(fqName: FqNameUnsafe?, typeCall: String) = buildString {
    append("fqName: ${fqName?.asString() ?: "fqName is unknown"}; ")
    append("typeCall: $typeCall")
}

// CHANGED: the session routes the syntax-navigation compat functions whose newest actuals recover
// the parse tree from session.syntaxComponent; upstream constructs the consumer with the diagnosed
// ranges only (below 2.5.20-dev-7101) or with the syntax component and a non-suppressing context
// (from 2.5.20-dev-7101 on)
internal class DebugDiagnosticConsumer(
    private val result: MutableList<KtDiagnostic>,
    private val diagnosedRangesToDiagnosticNames: Map<IntRange, Set<String>>,
    private val session: FirSession,
) {
    private companion object {
        private val KtSourceElementKind.isAllowedKindForDebugInfo: Boolean
            get() = this in allowedKindsForDebugInfoCompat || isExtraDebugInfoKindCompat()

        private val FORCE_REPORTING =
            setOf(
                KtDebugInfoDiagnostics.CSR_MIGHT_BE_USED,
                KtDebugInfoDiagnostics.CSR_MIGHT_BE_USED_INSTEAD_OF_IMPORT,
            )
    }

    fun report(factory: KtDiagnosticFactory0, sourceElement: KtSourceElement?) {
        if (sourceElement == null || !sourceElement.kind.isAllowedKindForDebugInfo) return

        // Lambda argument is always (?) duplicated by function literal
        // Block expression is always (?) duplicated by single block expression
        if (sourceElement.isLambdaArgumentOrBlockCompat()) return

        val availableDiagnostics =
            diagnosedRangesToDiagnosticNames[sourceElement.startOffset..sourceElement.endOffset]
        val noDiagnosticInTestDataFile =
            availableDiagnostics == null || factory.name !in availableDiagnostics
        if (noDiagnosticInTestDataFile && factory !in FORCE_REPORTING) {
            return
        }

        result.add(createSimpleDiagnosticCompat(sourceElement, factory))
    }

    fun report(
        factory: KtDiagnosticFactory1<String>,
        element: FirElement,
        argumentFactory: () -> String,
    ) {
        val sourceElement = element.source?.takeIf { it.kind.isAllowedKindForDebugInfo } ?: return

        // Lambda argument is always (?) duplicated by function literal
        // Block expression is always (?) duplicated by single block expression
        if (sourceElement.isLambdaArgumentOrBlockCompat()) return

        // Unfortunately I had to repeat positioning strategy logic here
        // (we need to check diagnostic range before applying it)
        val positionedElement = factory.getPositionedElement(sourceElement)

        val availableDiagnostics =
            diagnosedRangesToDiagnosticNames[
                positionedElement.startOffset..positionedElement.endOffset]
        if (availableDiagnostics == null || factory.name !in availableDiagnostics) {
            return
        }

        result.add(
            createDiagnosticWithParameters1Compat(positionedElement, argumentFactory(), factory),
        )
    }

    private fun KtDiagnosticFactory1<String>.getPositionedElement(
        sourceElement: KtSourceElement,
    ): KtSourceElement {
        return if (
            this === KtDebugInfoDiagnostics.CALL &&
                sourceElement.isQualifiedAccessExpressionCompat()
        ) {
            sourceElement.findSelectorOfQualifiedExpressionCompat(session)
        } else {
            sourceElement
        }
    }
}

public fun KtDiagnostic.toMetaInfos(
    module: TestModule,
    file: TestFile,
    globalMetadataInfoHandler: GlobalMetadataInfoHandler,
    lightTreeEnabled: Boolean,
    lightTreeComparingModeEnabled: Boolean,
    forceRenderArguments: Boolean = false,
    kmpCompilationMode: KmpCompilationMode? = null,
): List<FirDiagnosticCodeMetaInfo> {
    val ranges = textRangesCompat()
    return ranges.map { range ->
        val metaInfo =
            FirDiagnosticCodeMetaInfo(this, FirMetaInfoUtils.renderDiagnosticNoArgs, range)
        val shouldRenderArguments =
            forceRenderArguments ||
                globalMetadataInfoHandler
                    .getExistingMetaInfosForActualMetadata(file, metaInfo)
                    .any { it.description != null }
        if (shouldRenderArguments) {
            metaInfo.replaceRenderConfiguration(FirMetaInfoUtils.renderDiagnosticWithArgs)
        }
        if (lightTreeComparingModeEnabled) {
            metaInfo.attributes +=
                if (lightTreeEnabled) PsiLightTreeMetaInfoProcessor.LT
                else PsiLightTreeMetaInfoProcessor.PSI
        }
        if (file !in module.files) {
            val targetPlatform = module.targetPlatform(globalMetadataInfoHandler.testServices)
            metaInfo.attributes +=
                when {
                    targetPlatform.isJvm() -> "JVM"
                    targetPlatform.isJs() -> "JS"
                    targetPlatform.isNative() -> "NATIVE"
                    targetPlatform.isCommon() -> "COMMON"
                    else -> error("Unsupported targetPlatform $targetPlatform")
                }
        }
        metaInfo.addKmpCompilationTagsCompat(module, kmpCompilationMode)
        metaInfo
    }
}

private object KtDebugInfoDiagnostics : KtDiagnosticsContainer() {
    val DYNAMIC by debugInfo0()
    val CSR_MIGHT_BE_USED by debugInfo0()
    val CSR_MIGHT_BE_USED_INSTEAD_OF_IMPORT by debugInfo0()
    val EXPRESSION_TYPE by debugInfo1()
    val CALL by debugInfo1()
    val CALLABLE_OWNER by debugInfo1()

    override fun getRendererFactory(): BaseDiagnosticRendererFactory = Renderers

    private object Renderers : BaseDiagnosticRendererFactory() {
        override val MAP: KtDiagnosticFactoryToRendererMap by
            KtDiagnosticFactoryToRendererMap("DebugInfo") {
                it.put(DYNAMIC, "")
                it.put(CSR_MIGHT_BE_USED, "")
                it.put(CSR_MIGHT_BE_USED_INSTEAD_OF_IMPORT, "")
                it.put(EXPRESSION_TYPE, "{0}", TO_STRING)
                it.put(CALL, "{0}", TO_STRING)
                it.put(CALLABLE_OWNER, "{0}", TO_STRING)
            }
    }

    private fun debugInfo0() =
        object {
            operator fun provideDelegate(
                thisRef: Any?,
                prop: KProperty<*>,
            ): ReadOnlyProperty<Any?, KtDiagnosticFactory0> {
                return DummyDelegate(
                    KtDiagnosticFactory0(
                        "DEBUG_INFO_${prop.name}",
                        Severity.INFO,
                        PositioningStrategyKinds.DEFAULT,
                        this@KtDebugInfoDiagnostics.getRendererFactory(),
                    ),
                )
            }
        }

    private fun debugInfo1() =
        object {
            operator fun provideDelegate(
                thisRef: Any?,
                prop: KProperty<*>,
            ): ReadOnlyProperty<Any?, KtDiagnosticFactory1<String>> {
                return DummyDelegate(
                    KtDiagnosticFactory1(
                        "DEBUG_INFO_${prop.name}",
                        Severity.INFO,
                        PositioningStrategyKinds.DEFAULT,
                        this@KtDebugInfoDiagnostics.getRendererFactory(),
                    ),
                )
            }
        }
}
