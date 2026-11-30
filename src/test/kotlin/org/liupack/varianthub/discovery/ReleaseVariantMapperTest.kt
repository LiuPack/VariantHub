package org.liupack.varianthub.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReleaseVariantMapperTest {

    private val buildFolder = File("build/appPos")

    private fun rawModule(
        modulePath: String = ":appPos",
        moduleName: String = "appPos",
        ideModuleName: String = "szpos-android.appPos",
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
        name: String = "aliAbcpRelease",
        buildType: String = "release",
        assembleTaskName: String? = "assembleAliAbcpRelease",
        flavors: List<String> = listOf("aliAbcp"),
        versionName: String = "2.2.5",
        versionCode: Int? = 11120932,
        signed: Boolean = false,
    ) = RawVariant(
        name = name,
        buildType = buildType,
        productFlavors = flavors,
        displayName = name,
        assembleTaskName = assembleTaskName,
        applicationId = "com.ystpay.pos",
        versionName = versionName,
        versionCode = versionCode,
        signedByProject = signed,
    )

    @Test
    fun usesModelAssembleTaskNameWhenPresent() {
        val variant = ReleaseVariantMapper.releaseVariants(rawModule()).single()
        assertEquals(":appPos:assembleAliAbcpRelease", variant.assembleTask)
    }

    @Test
    fun fallsBackToAssemblePlusCapitalizedVariantName() {
        val result = ReleaseVariantMapper.releaseVariants(rawModule(variants = listOf(variant(assembleTaskName = null))))
        assertEquals(":appPos:assembleAliAbcpRelease", result.single().assembleTask)
    }

    @Test
    fun filtersOutNonReleaseBuildTypes() {
        val result = ReleaseVariantMapper.releaseVariants(
            rawModule(variants = listOf(variant(), variant(name = "aliDebug", buildType = "debug"))),
        )
        assertEquals(1, result.size)
        assertEquals("aliAbcpRelease", result.single().name)
    }

    @Test
    fun treatsBlankBuildTypeWithReleaseSuffixAsRelease() {
        val result = ReleaseVariantMapper.releaseVariants(
            rawModule(variants = listOf(variant(buildType = ""), variant(name = "aliDebug", buildType = ""))),
        )
        assertEquals(1, result.size)
        assertEquals("release", result.single().buildType)
    }

    @Test
    fun sortsVariantsByNameIgnoringCase() {
        val result = ReleaseVariantMapper.releaseVariants(
            rawModule(
                variants = listOf(
                    variant(name = "wxRelease", assembleTaskName = "assembleWxRelease"),
                    variant(name = "TongYongRelease", assembleTaskName = "assembleTongYongRelease"),
                    variant(name = "aliRelease", assembleTaskName = "assembleAliRelease"),
                ),
            ),
        )
        assertEquals(listOf("aliRelease", "TongYongRelease", "wxRelease"), result.map { it.name })
    }

    @Test
    fun keepsNestedModulePath() {
        val result = ReleaseVariantMapper.releaseVariants(rawModule(modulePath = ":feature:app"))
        assertEquals(":feature:app:assembleAliAbcpRelease", result.single().assembleTask)
    }

    @Test
    fun normalizesModulePaths() {
        assertEquals(":appPos", ReleaseVariantMapper.normalizeModulePath("appPos"))
        assertEquals(":appPos", ReleaseVariantMapper.normalizeModulePath(":appPos:"))
        assertEquals(":", ReleaseVariantMapper.normalizeModulePath(":"))
    }

    @Test
    fun rootModuleTaskHasNoPathPrefix() {
        val task = ReleaseVariantMapper.assembleTaskPath(":", variant())
        assertEquals("assembleAliAbcpRelease", task)
    }

    @Test
    fun returnsEmptyWhenBuildFolderMissing() {
        assertTrue(ReleaseVariantMapper.releaseVariants(rawModule(buildFolder = null)).isEmpty())
    }

    @Test
    fun copiesVariantMetadata() {
        val variant = ReleaseVariantMapper.releaseVariants(rawModule(variants = listOf(variant(signed = true)))).single()
        assertEquals("appPos", variant.app)
        assertEquals("2.2.5", variant.versionName)
        assertEquals(11120932, variant.versionCode)
        assertTrue(variant.signedByProject)
        assertEquals(listOf("aliAbcp"), variant.flavors)
    }

    @Test
    fun isReleaseRecognisesBuildTypeCaseInsensitively() {
        assertTrue(ReleaseVariantMapper.isRelease(variant(buildType = "RELEASE")))
        assertFalse(ReleaseVariantMapper.isRelease(variant(name = "xDebug", buildType = "debug")))
    }
}
