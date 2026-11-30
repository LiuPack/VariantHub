package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.time.Instant

class ApkLocatorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val locator = ApkLocator()

    private fun variant(
        name: String = "TongYongRelease",
        flavors: List<String> = listOf("TongYong"),
        buildFolder: File,
    ) = ReleaseVariant(
        app = "appPda",
        name = name,
        buildType = "release",
        flavors = flavors,
        displayName = name,
        assembleTask = ":appPda:assemble$name",
        applicationId = "com.example",
        versionName = "2.2.5",
        versionCode = 1,
        signedByProject = false,
        buildFolder = buildFolder,
    )

    private fun releaseDir(buildFolder: File, flavor: String = "TongYong"): File =
        File(buildFolder, "outputs/apk/$flavor/release").apply { mkdirs() }

    private fun writeMetadata(dir: File, variantName: String, vararg outputFiles: String) {
        dir.mkdirs()
        val elements = outputFiles.joinToString(",") { output ->
            "{\"type\":\"SINGLE\",\"versionCode\":1,\"versionName\":\"2.2.5\",\"outputFile\":\"$output\"}"
        }
        File(dir, "output-metadata.json").writeText(
            "{\"version\":3,\"artifactType\":{\"type\":\"APK\",\"kind\":\"Directory\"}," +
                "\"variantName\":\"$variantName\",\"elements\":[$elements],\"elementType\":\"File\"}",
        )
    }

    private fun apk(dir: File, name: String): File = File(dir, name).apply { writeText("fake-apk") }

    @Test
    fun locatesApkViaMetadataWithCustomFileName() {
        val build = tmp.newFolder("appPda")
        val dir = releaseDir(build)
        apk(dir, "v20-szPda-TongYong-release-2.2.5-11120932.apk")
        writeMetadata(dir, "TongYongRelease", "v20-szPda-TongYong-release-2.2.5-11120932.apk")

        val outcome = locator.locate(variant(buildFolder = build))
        assertTrue("期望找到，实际: " + outcome, outcome is ApkLocateOutcome.Found)
        val found = (outcome as ApkLocateOutcome.Found).apks
        assertEquals(1, found.size)
        assertEquals(ApkSource.METADATA, found.single().source)
        assertEquals("v20-szPda-TongYong-release-2.2.5-11120932.apk", found.single().file.fileName.toString())
    }

    @Test
    fun matchesVariantNameIgnoringCase() {
        val build = tmp.newFolder("appPda")
        val dir = releaseDir(build)
        apk(dir, "app.apk")
        writeMetadata(dir, "tongyongrelease", "app.apk")
        assertTrue(locator.locate(variant(buildFolder = build)) is ApkLocateOutcome.Found)
    }

    @Test
    fun collectsSplitApks() {
        val build = tmp.newFolder("appPos")
        val dir = releaseDir(build, "aliAbcp")
        apk(dir, "base.apk")
        apk(dir, "split-arm64.apk")
        writeMetadata(dir, "aliAbcpRelease", "base.apk", "split-arm64.apk")
        val found = (locator.locate(variant("aliAbcpRelease", listOf("aliAbcp"), build)) as ApkLocateOutcome.Found).apks
        assertEquals(2, found.size)
    }

    @Test
    fun fallsBackToScanWhenMetadataMissing() {
        val build = tmp.newFolder("appSelf")
        val dir = releaseDir(build, "TongYong")
        val file = apk(dir, "v20-szSelf-TongYong-release.apk")
        val found = (locator.locate(variant("TongYongRelease", listOf("TongYong"), build)) as ApkLocateOutcome.Found).apks
        assertEquals(ApkSource.SCAN, found.single().source)
        assertEquals(file.absolutePath, found.single().file.toFile().absolutePath)
    }

    @Test
    fun scanDoesNotConfuseFlavorBySubstring() {
        // aliRelease 不能匹配 aliAbcp 目录（"aliabcp" 以 "ali" 开头，但目录段不相等）
        val build = tmp.newFolder("appPos")
        val dir = releaseDir(build, "aliAbcp")
        apk(dir, "v20-szPos-aliAbcp-release.apk")
        val outcome = locator.locate(variant("aliRelease", listOf("ali"), build))
        assertTrue("不应匹配 aliAbcp，实际: " + outcome, outcome is ApkLocateOutcome.Missing)
        assertEquals(ApkLocateFailure.NO_APK_FOUND, (outcome as ApkLocateOutcome.Missing).failure)
    }

    @Test
    fun scanMatchesExactFlavorDirectory() {
        val build = tmp.newFolder("appPos")
        val dir = releaseDir(build, "ali")
        apk(dir, "v20-szPos-ali-release.apk")
        val outcome = locator.locate(variant("aliRelease", listOf("ali"), build))
        assertTrue(outcome is ApkLocateOutcome.Found)
    }

    @Test
    fun rejectsUnsignedOnlyOutput() {
        val build = tmp.newFolder("appPos")
        val dir = releaseDir(build, "ali")
        apk(dir, "app-release-unsigned.apk")
        val outcome = locator.locate(variant("aliRelease", listOf("ali"), build))
        assertTrue(outcome is ApkLocateOutcome.Missing)
        assertEquals(ApkLocateFailure.ONLY_UNSIGNED, (outcome as ApkLocateOutcome.Missing).failure)
    }

    @Test
    fun allowsUnsignedWhenRequested() {
        val build = tmp.newFolder("appPos")
        val dir = releaseDir(build, "ali")
        apk(dir, "app-release-unsigned.apk")
        assertTrue(locator.locate(variant("aliRelease", listOf("ali"), build), allowUnsigned = true) is ApkLocateOutcome.Found)
    }

    @Test
    fun flagsStaleOutput() {
        val build = tmp.newFolder("appPda")
        val dir = releaseDir(build)
        val file = apk(dir, "app.apk")
        writeMetadata(dir, "TongYongRelease", "app.apk")
        Files.setLastModifiedTime(file.toPath(), FileTime.from(Instant.now().minusSeconds(3600)))

        val found = (locator.locate(variant(buildFolder = build), buildStartedAt = Instant.now()) as ApkLocateOutcome.Found).apks
        assertTrue("应标记为旧产物", found.single().stale)
    }

    @Test
    fun freshOutputIsNotStale() {
        val build = tmp.newFolder("appPda")
        val dir = releaseDir(build)
        apk(dir, "app.apk")
        writeMetadata(dir, "TongYongRelease", "app.apk")
        val found = (locator.locate(variant(buildFolder = build), buildStartedAt = Instant.now()) as ApkLocateOutcome.Found).apks
        assertFalse(found.single().stale)
    }

    @Test
    fun reportsMissingOutputDir() {
        val build = tmp.newFolder("empty")
        val outcome = locator.locate(variant(buildFolder = build))
        assertEquals(ApkLocateFailure.NO_OUTPUT_DIR, (outcome as ApkLocateOutcome.Missing).failure)
    }

    @Test
    fun reportsNotFoundWhenMetadataPointsToMissingFile() {
        val build = tmp.newFolder("appPda")
        val dir = releaseDir(build)
        writeMetadata(dir, "TongYongRelease", "ghost.apk")
        val outcome = locator.locate(variant(buildFolder = build))
        assertTrue(outcome is ApkLocateOutcome.Missing)
        assertEquals(ApkLocateFailure.NO_APK_FOUND, (outcome as ApkLocateOutcome.Missing).failure)
    }
}
