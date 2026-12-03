package org.liupack.varianthub.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * @author LiuPack
 */
class ReleaseVariantMapperTest {

    private val buildFolder = File("build/appOne")

    private fun rawModule(
        modulePath: String = ":appOne",
        moduleName: String = "appOne",
        ideModuleName: String = "sample-android.appOne",
        variants: List<RawVariant> = listOf(variant()),
        buildFolder: File? = this.buildFolder,
    ) = RawModule(
        modulePath = modulePath,
        moduleName = moduleName,
        ideModuleName = ideModuleName,
        kind = RawModuleKind.APPLICATION,
        signingConfigNames = emptyList(),
        buildFolder = buildFolder,
        variants = variants,
    )

    private fun variant(
        name: String = "paidRelease",
        buildType: String = "release",
        assembleTaskName: String? = "assemblePaidRelease",
        flavors: List<String> = listOf("paid"),
        versionName: String = "1.2.2",
        versionCode: Int? = 10203,
        signed: Boolean = false,
    ) = RawVariant(
        name = name,
        buildType = buildType,
        productFlavors = flavors,
        displayName = name,
        assembleTaskName = assembleTaskName,
        applicationId = "com.example.app",
        versionName = versionName,
        versionCode = versionCode,
        signedByProject = signed,
    )

    @Test
    fun usesModelAssembleTaskNameWhenPresent() {
        val variant = ReleaseVariantMapper.releaseVariants(rawModule()).single()
        assertEquals(":appOne:assemblePaidRelease", variant.assembleTask)
    }

    @Test
    fun fallsBackToAssemblePlusCapitalizedVariantName() {
        val result = ReleaseVariantMapper.releaseVariants(rawModule(variants = listOf(variant(assembleTaskName = null))))
        assertEquals(":appOne:assemblePaidRelease", result.single().assembleTask)
    }

    @Test
    fun filtersOutNonReleaseBuildTypes() {
        val result = ReleaseVariantMapper.releaseVariants(
            rawModule(variants = listOf(variant(), variant(name = "ossDebug", buildType = "debug"))),
        )
        assertEquals(1, result.size)
        assertEquals("paidRelease", result.single().name)
    }

    @Test
    fun treatsBlankBuildTypeWithReleaseSuffixAsRelease() {
        val result = ReleaseVariantMapper.releaseVariants(
            rawModule(variants = listOf(variant(buildType = ""), variant(name = "ossDebug", buildType = ""))),
        )
        assertEquals(1, result.size)
        assertEquals("release", result.single().buildType)
    }

    @Test
    fun sortsVariantsByNameIgnoringCase() {
        val result = ReleaseVariantMapper.releaseVariants(
            rawModule(
                variants = listOf(
                    variant(name = "proRelease", assembleTaskName = "assembleProRelease"),
                    variant(name = "freeRelease", assembleTaskName = "assembleFreeRelease"),
                    variant(name = "ossRelease", assembleTaskName = "assembleOssRelease"),
                ),
            ),
        )
        assertEquals(listOf("freeRelease", "ossRelease", "proRelease"), result.map { it.name })
    }

    @Test
    fun keepsNestedModulePath() {
        val result = ReleaseVariantMapper.releaseVariants(rawModule(modulePath = ":feature:app"))
        assertEquals(":feature:app:assemblePaidRelease", result.single().assembleTask)
    }

    @Test
    fun normalizesModulePaths() {
        assertEquals(":appOne", ReleaseVariantMapper.normalizeModulePath("appOne"))
        assertEquals(":appOne", ReleaseVariantMapper.normalizeModulePath(":appOne:"))
        assertEquals(":", ReleaseVariantMapper.normalizeModulePath(":"))
    }

    @Test
    fun rootModuleTaskHasNoPathPrefix() {
        val task = ReleaseVariantMapper.assembleTaskPath(":", variant())
        assertEquals("assemblePaidRelease", task)
    }

    @Test
    fun returnsEmptyWhenBuildFolderMissing() {
        assertTrue(ReleaseVariantMapper.releaseVariants(rawModule(buildFolder = null)).isEmpty())
    }

    @Test
    fun copiesVariantMetadata() {
        val variant = ReleaseVariantMapper.releaseVariants(rawModule(variants = listOf(variant(signed = true)))).single()
        assertEquals("appOne", variant.app)
        assertEquals("1.2.2", variant.versionName)
        assertEquals(10203, variant.versionCode)
        assertTrue(variant.signedByProject)
        assertEquals(listOf("paid"), variant.flavors)
    }

    @Test
    fun isReleaseRecognisesBuildTypeCaseInsensitively() {
        assertTrue(ReleaseVariantMapper.isRelease(variant(buildType = "RELEASE")))
        assertFalse(ReleaseVariantMapper.isRelease(variant(name = "xDebug", buildType = "debug")))
    }
}
