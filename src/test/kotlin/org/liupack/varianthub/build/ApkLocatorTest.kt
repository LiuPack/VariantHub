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

/**
 * @author LiuPack
 */
class ApkLocatorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val locator = ApkLocator()

    private fun variant(
        name: String = "freeRelease",
        flavors: List<String> = listOf("free"),
        buildFolder: File,
    ) = ReleaseVariant(
        app = "appThree",
        name = name,
        buildType = "release",
        flavors = flavors,
        displayName = name,
        assembleTask = ":appThree:assemble$name",
        applicationId = "com.example",
        versionName = "1.2.2",
        versionCode = 1,
        signedByProject = false,
        buildFolder = buildFolder,
    )

    private fun releaseDir(buildFolder: File, flavor: String = "free"): File =
        File(buildFolder, "outputs/apk/$flavor/release").apply { mkdirs() }

    private fun writeMetadata(dir: File, variantName: String, vararg outputFiles: String) {
        dir.mkdirs()
        val elements = outputFiles.joinToString(",") { output ->
            "{\"type\":\"SINGLE\",\"versionCode\":1,\"versionName\":\"1.2.2\",\"outputFile\":\"$output\"}"
        }
        File(dir, "output-metadata.json").writeText(
            "{\"version\":3,\"artifactType\":{\"type\":\"APK\",\"kind\":\"Directory\"}," +
                "\"variantName\":\"$variantName\",\"elements\":[$elements],\"elementType\":\"File\"}",
        )
    }

    private fun apk(dir: File, name: String): File = File(dir, name).apply { writeText("fake-apk") }

    @Test
    fun locatesApkViaMetadataWithCustomFileName() {
        val build = tmp.newFolder("appThree")
        val dir = releaseDir(build)
        apk(dir, "v20-sample-free-release-1.2.2-10203.apk")
        writeMetadata(dir, "freeRelease", "v20-sample-free-release-1.2.2-10203.apk")

        val outcome = locator.locate(variant(buildFolder = build))
        assertTrue("期望找到，实际: " + outcome, outcome is ApkLocateOutcome.Found)
        val found = (outcome as ApkLocateOutcome.Found).apks
        assertEquals(1, found.size)
        assertEquals(ApkSource.METADATA, found.single().source)
        assertEquals("v20-sample-free-release-1.2.2-10203.apk", found.single().file.fileName.toString())
    }

    @Test
    fun matchesVariantNameIgnoringCase() {
        val build = tmp.newFolder("appThree")
        val dir = releaseDir(build)
        apk(dir, "app.apk")
        writeMetadata(dir, "freerelease", "app.apk")
        assertTrue(locator.locate(variant(buildFolder = build)) is ApkLocateOutcome.Found)
    }

    @Test
    fun collectsSplitApks() {
        val build = tmp.newFolder("appOne")
        val dir = releaseDir(build, "paid")
        apk(dir, "base.apk")
        apk(dir, "split-arm64.apk")
        writeMetadata(dir, "paidRelease", "base.apk", "split-arm64.apk")
        val found = (locator.locate(variant("paidRelease", listOf("paid"), build)) as ApkLocateOutcome.Found).apks
        assertEquals(2, found.size)
    }

    @Test
    fun fallsBackToScanWhenMetadataMissing() {
        val build = tmp.newFolder("appTwo")
        val dir = releaseDir(build, "free")
        val file = apk(dir, "v20-sample-free-release.apk")
        val found = (locator.locate(variant("freeRelease", listOf("free"), build)) as ApkLocateOutcome.Found).apks
        assertEquals(ApkSource.SCAN, found.single().source)
        assertEquals(file.absolutePath, found.single().file.toFile().absolutePath)
    }

    @Test
    fun scanDoesNotConfuseFlavorBySubstring() {
        // ossRelease 不能匹配 paid 目录：目录段必须完全相等，不能做子串匹配
        val build = tmp.newFolder("appOne")
        val dir = releaseDir(build, "paid")
        apk(dir, "v20-sample-paid-release.apk")
        val outcome = locator.locate(variant("ossRelease", listOf("oss"), build))
        assertTrue("不应匹配 paid，实际: " + outcome, outcome is ApkLocateOutcome.Missing)
        assertEquals(ApkLocateFailure.NO_APK_FOUND, (outcome as ApkLocateOutcome.Missing).failure)
    }

    @Test
    fun scanMatchesExactFlavorDirectory() {
        val build = tmp.newFolder("appOne")
        val dir = releaseDir(build, "oss")
        apk(dir, "v20-sample-oss-release.apk")
        val outcome = locator.locate(variant("ossRelease", listOf("oss"), build))
        assertTrue(outcome is ApkLocateOutcome.Found)
    }

    @Test
    fun rejectsUnsignedOnlyOutput() {
        val build = tmp.newFolder("appOne")
        val dir = releaseDir(build, "oss")
        apk(dir, "app-release-unsigned.apk")
        val outcome = locator.locate(variant("ossRelease", listOf("oss"), build))
        assertTrue(outcome is ApkLocateOutcome.Missing)
        assertEquals(ApkLocateFailure.ONLY_UNSIGNED, (outcome as ApkLocateOutcome.Missing).failure)
    }

    @Test
    fun allowsUnsignedWhenRequested() {
        val build = tmp.newFolder("appOne")
        val dir = releaseDir(build, "oss")
        apk(dir, "app-release-unsigned.apk")
        assertTrue(locator.locate(variant("ossRelease", listOf("oss"), build), allowUnsigned = true) is ApkLocateOutcome.Found)
    }

    @Test
    fun flagsStaleOutput() {
        val build = tmp.newFolder("appThree")
        val dir = releaseDir(build)
        val file = apk(dir, "app.apk")
        writeMetadata(dir, "freeRelease", "app.apk")
        Files.setLastModifiedTime(file.toPath(), FileTime.from(Instant.now().minusSeconds(3600)))

        val found = (locator.locate(variant(buildFolder = build), buildStartedAt = Instant.now()) as ApkLocateOutcome.Found).apks
        assertTrue("应标记为旧产物", found.single().stale)
    }

    @Test
    fun freshOutputIsNotStale() {
        val build = tmp.newFolder("appThree")
        val dir = releaseDir(build)
        apk(dir, "app.apk")
        writeMetadata(dir, "freeRelease", "app.apk")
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
        val build = tmp.newFolder("appThree")
        val dir = releaseDir(build)
        writeMetadata(dir, "freeRelease", "ghost.apk")
        val outcome = locator.locate(variant(buildFolder = build))
        assertTrue(outcome is ApkLocateOutcome.Missing)
        assertEquals(ApkLocateFailure.NO_APK_FOUND, (outcome as ApkLocateOutcome.Missing).failure)
    }
}
