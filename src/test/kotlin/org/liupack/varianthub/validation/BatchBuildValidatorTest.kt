package org.liupack.varianthub.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.liupack.varianthub.discovery.IssueSeverity
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File
import java.nio.file.Path
import java.time.ZonedDateTime

/**
 * @author LiuPack
 */
class BatchBuildValidatorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val now = ZonedDateTime.parse("2026-11-30T11:30:00+08:00")

    private fun variant(
        app: String = "appOne",
        name: String = "ossRelease",
        versionName: String = "1.2.3",
    ) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = listOf(name.removeSuffix("Release")),
        displayName = name,
        assembleTask = ":$app:assemble$name",
        applicationId = "com.example.$app",
        versionName = versionName,
        versionCode = 1,
        signedByProject = false,
        buildFolder = File("build/$app"),
    )

    private fun request(
        selected: List<ReleaseVariant> = listOf(variant()),
        outputDir: Path = tmp.newFolder("out").toPath(),
        zipTemplate: String = "{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip",
        entryTemplate: String = "{app}-{variant}-{versionName}.apk",
        continueOnFailure: Boolean = true,
    ) = ValidationRequest(
        projectName = "sample-android",
        selected = selected,
        outputDir = outputDir,
        zipTemplate = zipTemplate,
        entryTemplate = entryTemplate,
        now = now,
        continueOnFailure = continueOnFailure,
    )

    @Test
    fun reportsMissingSelection() {
        val result = BatchBuildValidator.validate(request(selected = emptyList()))
        assertTrue(result.hasError)
        assertEquals(1, result.errorCount)
        assertEquals(
            org.liupack.varianthub.VariantHubBundle.message("validate.noSelection"),
            result.issues.single().message,
        )
    }

    @Test
    fun rendersNamesForValidRequest() {
        val result = BatchBuildValidator.validate(request())
        assertFalse("不应有错误: " + result.issues, result.hasError)
        assertEquals("sample-android-1.2.3-20261130-1130.zip", result.zipName)
        assertEquals(listOf("appOne-ossRelease-1.2.3.apk"), result.entryNames)
    }

    @Test
    fun reportsUnknownZipVariables() {
        val result = BatchBuildValidator.validate(request(zipTemplate = "{projectName}-{bogus}.zip"))
        assertTrue(result.hasError)
        assertTrue(result.issues.any { it.message.contains("bogus") })
        assertEquals(null, result.zipName)
    }

    @Test
    fun reportsUnknownEntryVariables() {
        val result = BatchBuildValidator.validate(request(entryTemplate = "{app}-{oops}.apk"))
        assertTrue(result.hasError)
        assertTrue(result.issues.any { it.message.contains("oops") })
        assertTrue(result.entryNames.isEmpty())
    }

    @Test
    fun reportsBlankOutputDir() {
        val result = BatchBuildValidator.validate(request(outputDir = Path.of("")))
        assertTrue(result.hasError)
        assertEquals(1, result.errorCount)
    }

    @Test
    fun reportsOutputDirThatIsAFile() {
        val file = tmp.newFile("not-a-dir.txt")
        val result = BatchBuildValidator.validate(request(outputDir = file.toPath()))
        assertTrue(result.hasError)
        assertTrue(
            "应提示不是目录，实际: " + result.issues.single().message,
            result.issues.single().message.isNotBlank(),
        )
    }

    @Test
    fun reportsDuplicateEntryNames() {
        val result = BatchBuildValidator.validate(
            request(
                selected = listOf(variant(name = "ossRelease"), variant(name = "proRelease")),
                entryTemplate = "{app}.apk",
            ),
        )
        assertTrue(result.hasError)
        assertTrue(result.issues.any { it.message.isNotBlank() })
    }

    @Test
    fun usesMultiVersionWhenVersionsDiffer() {
        val result = BatchBuildValidator.validate(
            request(selected = listOf(variant(versionName = "1.0"), variant(versionName = "2.0"))),
        )
        assertNotNull(result.zipName)
        assertTrue(result.zipName!!.contains("multi"))
    }

    @Test
    fun warnsOnMissingVersionName() {
        val result = BatchBuildValidator.validate(request(selected = listOf(variant(versionName = ""))))
        assertFalse(result.hasError)
        assertTrue(result.issues.any { it.severity == IssueSeverity.WARNING })
    }

    @Test
    fun warnsWhenMultipleVariantsWithoutContinue() {
        val result = BatchBuildValidator.validate(
            request(
                selected = listOf(variant(name = "ossRelease"), variant(name = "proRelease")),
                continueOnFailure = false,
            ),
        )
        assertFalse(result.hasError)
        val expected = org.liupack.varianthub.VariantHubBundle.message("validate.multiWithoutContinue")
        assertTrue(result.issues.any { it.message == expected })
    }

    @Test
    fun noContinueWarningForSingleVariant() {
        val result = BatchBuildValidator.validate(request(continueOnFailure = false))
        val expected = org.liupack.varianthub.VariantHubBundle.message("validate.multiWithoutContinue")
        assertFalse(result.issues.any { it.message == expected })
    }

    @Test
    fun countsEntriesForEachSelection() {
        val result = BatchBuildValidator.validate(
            request(
                selected = listOf(
                    variant(app = "appOne", name = "ossRelease"),
                    variant(app = "appTwo", name = "freeRelease"),
                    variant(app = "appThree", name = "payRelease"),
                ),
            ),
        )
        assertFalse(result.hasError)
        assertEquals(3, result.entryNames.size)
    }
}
