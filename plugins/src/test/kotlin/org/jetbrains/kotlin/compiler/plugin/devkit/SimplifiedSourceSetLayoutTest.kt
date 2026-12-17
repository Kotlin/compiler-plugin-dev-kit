package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SimplifiedSourceSetLayoutTest {
    private val projectDir = File("/project")

    @Test
    fun `flattens the common source sets`() {
        assertEquals("main", simplifiedSourceSetDirName("commonMain"))
        assertEquals("test", simplifiedSourceSetDirName("commonTest"))
        assertEquals("testFixtures", simplifiedSourceSetDirName("commonTestFixtures"))
    }

    @Test
    fun `keeps the name of every other source set`() {
        for (sourceSetName in
            listOf("generateTests", "generateTestsJs", "pre250Main", "jsTest", "ideMain")) {
            assertEquals(sourceSetName, simplifiedSourceSetDirName(sourceSetName))
        }
    }

    @Test
    fun `derives the test data directory from the flat name`() {
        assertEquals("testData", simplifiedSourceSetDataDirName("commonTest"))
        assertEquals("jsTestData", simplifiedSourceSetDataDirName("jsTest"))
        assertEquals("pre250TestData", simplifiedSourceSetDataDirName("pre250Test"))
    }

    @Test
    fun `derives the resources directory from the flat name`() {
        assertEquals("mainResources", simplifiedSourceSetResourcesDirName("commonMain"))
        assertEquals(
            "testFixturesResources",
            simplifiedSourceSetResourcesDirName("commonTestFixtures"),
        )
        assertEquals("pre250MainResources", simplifiedSourceSetResourcesDirName("pre250Main"))
        assertEquals(
            "generateTestsJsResources",
            simplifiedSourceSetResourcesDirName("generateTestsJs"),
        )
    }

    @Test
    fun `remaps a source set that sits at the conventional directory`() {
        assertEquals(
            listOf(File("/project/main")),
            simplifiedKotlinSrcDirs(
                setOf(File("/project/src/commonMain/kotlin")),
                "commonMain",
                projectDir,
            ),
        )
    }

    @Test
    fun `remaps a per-target generateTests source set by its directory`() {
        assertEquals(
            listOf(File("/project/generateTestsJs")),
            simplifiedKotlinSrcDirs(
                setOf(File("/project/src/generateTestsJs/kotlin")),
                "k2420_dev_7885GenerateTests",
                projectDir,
            ),
        )
    }

    @Test
    fun `leaves customized and empty directories alone`() {
        assertNull(
            simplifiedKotlinSrcDirs(setOf(File("/project/custom")), "commonMain", projectDir),
        )
        assertNull(
            simplifiedKotlinSrcDirs(
                setOf(File("/project/src/commonMain/kotlin"), File("/project/generated")),
                "commonMain",
                projectDir,
            ),
        )
        assertNull(simplifiedKotlinSrcDirs(emptySet(), "k2420_dev_7885Main", projectDir))
    }

    @Test
    fun `remapping is idempotent`() {
        val remapped =
            simplifiedKotlinSrcDirs(
                setOf(File("/project/src/commonTest/kotlin")),
                "commonTest",
                projectDir,
            ) ?: error("expected the conventional directories to be remapped")

        assertEquals(listOf(File("/project/test")), remapped)
        assertNull(simplifiedKotlinSrcDirs(remapped.toSet(), "commonTest", projectDir))
    }

    @Test
    fun `remaps the test data of a test source set`() {
        assertEquals(
            listOf(File("/project/testData")),
            simplifiedResourceSrcDirs(
                setOf(File("/project/src/commonTest/data")),
                "commonTest",
                projectDir,
            ),
        )
    }

    @Test
    fun `remaps the resources of a source set that sits at the conventional directory`() {
        assertEquals(
            listOf(File("/project/mainResources")),
            simplifiedResourceSrcDirs(
                setOf(File("/project/src/commonMain/resources")),
                "commonMain",
                projectDir,
            ),
        )
    }

    @Test
    fun `remaps a per-target generateTests source set by its resources directory`() {
        assertEquals(
            listOf(File("/project/generateTestsIdeResources")),
            simplifiedResourceSrcDirs(
                setOf(File("/project/src/generateTestsIde/resources")),
                "k2420_dev_7885GenerateTests",
                projectDir,
            ),
        )
    }

    @Test
    fun `remaps the test data and resources entries and keeps the rest`() {
        assertEquals(
            listOf(
                File("/project/src/jsTest/generated"),
                File("/project/jsTestResources"),
                File("/project/jsTestData"),
            ),
            simplifiedResourceSrcDirs(
                setOf(
                    File("/project/src/jsTest/generated"),
                    File("/project/src/jsTest/resources"),
                    File("/project/src/jsTest/data"),
                ),
                "jsTest",
                projectDir,
            ),
        )
    }

    @Test
    fun `leaves customized and empty resource directories alone`() {
        assertNull(
            simplifiedResourceSrcDirs(
                setOf(File("/project/src/commonMain/generated")),
                "commonMain",
                projectDir,
            ),
        )
        assertNull(simplifiedResourceSrcDirs(emptySet(), "k2420_dev_7885Main", projectDir))
    }

    @Test
    fun `remapping the resources is idempotent`() {
        val remapped =
            simplifiedResourceSrcDirs(
                setOf(File("/project/src/commonTestFixtures/resources")),
                "commonTestFixtures",
                projectDir,
            ) ?: error("expected the conventional directories to be remapped")

        assertEquals(listOf(File("/project/testFixturesResources")), remapped)
        assertNull(simplifiedResourceSrcDirs(remapped.toSet(), "commonTestFixtures", projectDir))
    }
}
