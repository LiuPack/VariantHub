package org.liupack.varianthub.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * @author LiuPack
 */
class AndroidTargetDiscoveryTest {

    private fun variant(name: String = "paidRelease", buildType: String = "release") = RawVariant(
        name = name,
        buildType = buildType,
        productFlavors = emptyList(),
        displayName = name,
        assembleTaskName = "assemble$name",
        applicationId = "com.example",
        versionName = "1.0",
        versionCode = 1,
        signedByProject = false,
    )

    private fun module(
        path: String,
        kind: RawModuleKind = RawModuleKind.APPLICATION,
        variants: List<RawVariant> = listOf(variant()),
        buildFolder: File? = File("build/$path"),
        ideModuleName: String = "sample-android.${path.removePrefix(":")}",
        moduleName: String = path.removePrefix(":"),
    ) = RawModule(
        modulePath = path,
        moduleName = moduleName,
        ideModuleName = ideModuleName,
        kind = kind,
        signingConfigNames = emptyList(),
        buildFolder = buildFolder,
        variants = variants,
    )

    private fun discover(vararg modules: RawModule): DiscoveryResult =
        AndroidTargetDiscovery(object : AndroidModelReader {
            override fun read(): List<RawModule> = modules.toList()
        }).discover()

    @Test
    fun emptyModelProducesNoModelError() {
        val result = discover()
        assertTrue(result.apps.isEmpty())
        assertTrue(result.hasError)
        assertEquals(1, result.issues.size)
        assertFalse(result.issues.single().message.isBlank())
    }

    @Test
    fun libraryOnlyProjectProducesNoApplicationError() {
        val result = discover(module(":lib", kind = RawModuleKind.LIBRARY))
        assertTrue(result.apps.isEmpty())
        assertTrue(result.hasError)
    }

    @Test
    fun listsOnlyApplicationModulesSortedByName() {
        val result = discover(
            module(":appTwo"),
            module(":lib", kind = RawModuleKind.LIBRARY),
            module(":appThree"),
            module(":appOne"),
        )
        assertEquals(listOf("appOne", "appThree", "appTwo"), result.apps.map { it.moduleName })
        assertEquals(3, result.variantCount)
        assertFalse(result.hasError)
    }

    @Test
    fun dedupesSourceSetModulesByGradlePath() {
        val result = discover(
            module(":appOne", ideModuleName = "sample-android.appOne"),
            module(":appOne", ideModuleName = "sample-android.appOne.main"),
            module(":appOne", ideModuleName = "sample-android.appOne.androidTest", variants = emptyList()),
            module(":appOne", ideModuleName = "sample-android.appOne.unitTest", variants = emptyList()),
        )
        assertEquals(1, result.apps.size)
        assertEquals("appOne", result.apps.single().moduleName)
        assertEquals(1, result.variantCount)
    }

    @Test
    fun prefersModuleWithVariantsWhenDeduping() {
        val result = discover(
            module(":appOne", ideModuleName = "sample-android.appOne", variants = emptyList()),
            module(":appOne", ideModuleName = "sample-android.appOne.main"),
        )
        assertEquals(1, result.apps.size)
        assertEquals(1, result.variantCount)
    }

    @Test
    fun appWithoutReleaseVariantIsExcludedWithWarning() {
        val result = discover(
            module(":appOne"),
            module(":debugOnly", variants = listOf(variant(name = "xDebug", buildType = "debug"))),
        )
        assertEquals(1, result.apps.size)
        assertEquals(1, result.issues.size)
        assertEquals(IssueSeverity.WARNING, result.issues.single().severity)
        assertFalse(result.hasError)
    }

    @Test
    fun appWithoutBuildFolderIsExcludedWithWarning() {
        val result = discover(module(":appOne", buildFolder = null))
        assertTrue(result.apps.isEmpty())
        assertTrue(result.issues.any { it.severity == IssueSeverity.WARNING })
    }

    @Test
    fun addsSyncHintWhenNothingIsBuildable() {
        val result = discover(module(":appOne", variants = emptyList()))
        assertTrue(result.apps.isEmpty())
        assertEquals(2, result.issues.size)
        assertTrue(result.issues.any { it.message.contains("Sync") })
    }

    @Test
    fun carriesProjectSigningConfigs() {
        val raw = RawModule(
            modulePath = ":appThree",
            moduleName = "appThree",
            ideModuleName = "sample-android.appThree",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appThree"),
            variants = listOf(variant()),
            signingConfigs = listOf(RawSigningConfig("release", "D:/keys/appThree.jks", "appThree")),
        )
        val target = discover(raw).apps.single()
        assertEquals(1, target.projectSigningConfigs.size)
        assertEquals("D:/keys/appThree.jks", target.projectSigningConfigs.single().storeFile)
        assertEquals("appThree", target.projectSigningConfigs.single().keyAlias)
    }

    @Test
    fun dropsSigningConfigsWithoutStoreFile() {
        val raw = RawModule(
            modulePath = ":appOne",
            moduleName = "appOne",
            ideModuleName = "sample-android.appOne",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appOne"),
            variants = listOf(variant()),
            signingConfigs = listOf(RawSigningConfig("release", null, "alpha")),
        )
        assertTrue(discover(raw).apps.single().projectSigningConfigs.isEmpty())
    }

    @Test
    fun carriesExistingSigningNames() {
        val raw = RawModule(
            modulePath = ":appThree",
            moduleName = "appThree",
            ideModuleName = "sample-android.appThree",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appThree"),
            variants = listOf(variant()),
        )
        assertEquals(listOf("release"), discover(raw).apps.single().existingSigningNames)
    }
}
