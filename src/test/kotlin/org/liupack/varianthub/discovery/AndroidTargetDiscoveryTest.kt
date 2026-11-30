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
    ) = RawModule(
        modulePath = path,
        moduleName = path.removePrefix(":"),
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
        assertEquals(IssueSeverity.WARNING, result.issues.single().severity)
    }

    @Test
    fun carriesExistingSigningNames() {
        val raw = RawModule(
            modulePath = ":appPda",
            moduleName = "appPda",
            kind = RawModuleKind.APPLICATION,
            signingConfigNames = listOf("release"),
            buildFolder = File("build/appPda"),
            variants = listOf(variant()),
        )
        assertEquals(listOf("release"), discover(raw).apps.single().existingSigningNames)
    }
}
