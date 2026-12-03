package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File
import java.nio.file.Files
import java.time.Instant

/**
 * @author LiuPack
 */
class ZipExtrasTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun artifact(app: String, variant: String, sha: String = "a".repeat(64)) = ApkArtifact(
        app = app,
        variant = variant,
        applicationId = "com.example",
        versionName = "1.0",
        versionCode = 1,
        file = File("fake.apk").toPath(),
        bytes = 1024,
        sha256 = sha,
        signed = true,
        source = "metadata",
    )

    private val nameOf: (ApkArtifact) -> String = { "${it.app}-${it.variant}.apk" }

    @Test
    fun sha256SumsIsSortedAndFormatted() {
        val text = ZipExtras.sha256Sums(
            listOf(artifact("appTwo", "freeRelease", "b".repeat(64)), artifact("appOne", "ossRelease", "a".repeat(64))),
            nameOf,
        )
        val lines = text.trim().split("\n")
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("a".repeat(64)))
        assertTrue(lines[0].endsWith("appOne-ossRelease.apk"))
        assertTrue(lines[1].startsWith("b".repeat(64)))
    }

    @Test
    fun buildInfoContainsArtifactsAndNoSecrets() {
        val json = ZipExtras.buildInfo(
            artifacts = listOf(artifact("appOne", "ossRelease")),
            entryNameOf = nameOf,
            zipName = "bundle.zip",
            pluginVersion = "1.0.0",
            generatedAt = Instant.parse("2026-11-30T12:00:00Z"),
            projectName = "sample-android",
        )
        assertTrue(json.contains("\"apkCount\": 1"))
        assertTrue(json.contains("\"app\": \"appOne\""))
        assertTrue(json.contains("\"pluginVersion\": \"1.0.0\""))
        assertTrue(json.contains("2026-11-30T12:00:00Z"))
        assertFalse(json.lowercase().contains("password"))
        assertFalse(json.lowercase().contains("secret"))
    }

    @Test
    fun buildInfoEscapesQuotes() {
        val json = ZipExtras.buildInfo(
            artifacts = emptyList(),
            entryNameOf = nameOf,
            zipName = "a\"b.zip",
            pluginVersion = "1",
            generatedAt = Instant.EPOCH,
            projectName = "proj",
        )
        assertTrue(json.contains("a\\\"b.zip"))
    }

    @Test
    fun mappingEntryNameUsesAppAndVariant() {
        assertEquals(
            "mappings/appOne-ossRelease-mapping.txt",
            ZipExtras.mappingEntryName(artifact("appOne", "ossRelease")),
        )
    }

    @Test
    fun findsMappingFileForFlavor() {
        val build = tmp.newFolder("appOne")
        val mappingDir = File(build, "outputs/mapping/oss/release").apply { mkdirs() }
        val mapping = File(mappingDir, "mapping.txt").apply { writeText("com.example -> a:") }
        val variant = variant("ossRelease", listOf("oss"), build)
        assertEquals(mapping.toPath(), ZipExtras.findMappingFile(variant))
    }

    @Test
    fun returnsNullWhenMappingMissing() {
        val build = tmp.newFolder("appTwo")
        Files.createDirectories(File(build, "outputs/apk/free/release").toPath())
        assertNull(ZipExtras.findMappingFile(variant("freeRelease", listOf("free"), build)))
    }

    @Test
    fun findsMappingFileWhenOtherFlavorsPresent() {
        val build = tmp.newFolder("appOne")
        File(build, "outputs/mapping/paid/release").mkdirs()
        File(build, "outputs/mapping/paid/release/mapping.txt").writeText("wrong")
        File(build, "outputs/mapping/oss/release").mkdirs()
        val right = File(build, "outputs/mapping/oss/release/mapping.txt").apply { writeText("right") }
        val found = ZipExtras.findMappingFile(variant("ossRelease", listOf("oss"), build))
        assertNotNull(found)
        assertEquals("right", Files.readString(found!!))
    }

    private fun variant(name: String, flavors: List<String>, build: File) = ReleaseVariant(
        app = "app",
        name = name,
        buildType = "release",
        flavors = flavors,
        displayName = name,
        assembleTask = ":app:assemble" + name.replaceFirstChar { it.uppercaseChar() },
        applicationId = "com.example",
        versionName = "1.0",
        versionCode = 1,
        signedByProject = true,
        buildFolder = build,
        modulePath = ":app",
    )
}
