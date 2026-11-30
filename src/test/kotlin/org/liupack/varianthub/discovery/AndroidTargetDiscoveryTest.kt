package org.liupack.varianthub.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AndroidTargetDiscoveryTest {

    private fun variant(name: String = "aliAbcpRelease", buildType: String = "release") = RawVariant(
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
        ideModuleName: String = "szpos-android.${path.removePrefix(":")}",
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
            module(":appSelf"),
            module(":lib", kind = RawModuleKind.LIBRARY),
            module(":appPda"),
            module(":appPos"),
        )
        assertEquals(listOf("appPda", "appPos", "appSelf"), result.apps.map { it.moduleName })
        assertEquals(3, result.variantCount)
        assertFalse(result.hasError)
    }

    @Test
    fun dedupesSourceSetModulesByGradlePath() {
        val result = discover(
            module(":appPos", ideModuleName = "szpos-android.appPos"),
            module(":appPos", ideModuleName = "szpos-android.appPos.main"),
            module(":appPos", ideModuleName = "szpos-android.appPos.androidTest", variants = emptyList()),
            module(":appPos", ideModuleName = "szpos-android.appPos.unitTest", variants = emptyList()),
        )
        assertEquals(1, result.apps.size)
        assertEquals("appPos", result.apps.single().moduleName)
        assertEquals(1, result.variantCount)
    }

    @Test
    fun prefersModuleWithVariantsWhenDeduping() {
        val result = discover(
            module(":appPos", ideModuleName = "szpos-android.appPos", variants = emptyList()),
            module(":appPos", ideModuleName = "szpos-android.appPos.main"),
        )
        assertEquals(1, result.apps.size)
        assertEquals(1, result.variantCount)
    }

    @Test
    fun appWithoutReleaseVariantIsExcludedWithWarning() {
        val result = discover(
            module(":appPos"),
            module(":debugOnly", variants = listOf(variant(name = "xDebug", buildType = "debug"))),
        )
        assertEquals(1, result.apps.size)
        assertEquals(1, result.issues.size)
        assertEquals(IssueSeverity.WARNING, result.issues.single().severity)
        assertFalse(result.hasError)
    }

    @Test
    fun appWithoutBuildFolderIsExcludedWithWarning() {
        val result = discover(module(":appPos", buildFolder = null))
        assertTrue(result.apps.isEmpty())
        assertTrue(result.issues.any { it.severity == IssueSeverity.WARNING })
    }

    @Test
    fun addsSyncHintWhenNothingIsBuildable() {
        val result = discover(module(":appPos", variants = emptyList()))
        assertTrue(result.apps.isEmpty())
        assertEquals(2, result.issues.size)
        assertTrue(result.issues.any { it.message.contains("Sync") })
    }

    @Test
    fun carriesProjectSigningConfigs() {
        val raw = RawModule(
            modulePath = ":appPda",
            moduleName = "appPda",
            ideModuleName = "szpos-android.appPda",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appPda"),
            variants = listOf(variant()),
            signingConfigs = listOf(RawSigningConfig("release", "D:/keys/pda.jks", "pda")),
        )
        val target = discover(raw).apps.single()
        assertEquals(1, target.projectSigningConfigs.size)
        assertEquals("D:/keys/pda.jks", target.projectSigningConfigs.single().storeFile)
        assertEquals("pda", target.projectSigningConfigs.single().keyAlias)
    }

    @Test
    fun dropsSigningConfigsWithoutStoreFile() {
        val raw = RawModule(
            modulePath = ":appPos",
            moduleName = "appPos",
            ideModuleName = "szpos-android.appPos",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appPos"),
            variants = listOf(variant()),
            signingConfigs = listOf(RawSigningConfig("release", null, "ali")),
        )
        assertTrue(discover(raw).apps.single().projectSigningConfigs.isEmpty())
    }

    @Test
    fun carriesExistingSigningNames() {
        val raw = RawModule(
            modulePath = ":appPda",
            moduleName = "appPda",
            ideModuleName = "szpos-android.appPda",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appPda"),
            variants = listOf(variant()),
        )
        assertEquals(listOf("release"), discover(raw).apps.single().existingSigningNames)
    }
}
