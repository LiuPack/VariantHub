package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Test
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File
import java.time.ZonedDateTime

/**
 * @author LiuPack
 */
class TemplateValuesTest {

    private val now = ZonedDateTime.parse("2026-11-30T09:05:07+08:00")

    private fun variant(
        app: String = "appTwo",
        name: String = "freeRelease",
        versionName: String = "1.2.3",
        versionCode: Int? = 10203,
        flavors: List<String> = listOf("free"),
    ) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = flavors,
        displayName = name,
        assembleTask = ":$app:assemble$name",
        applicationId = "com.example.app",
        versionName = versionName,
        versionCode = versionCode,
        signedByProject = true,
        buildFolder = File("build/$app"),
    )

    @Test
    fun zipValuesIncludeDateAndCount() {
        val values = TemplateValues.zip("sample-android", listOf(variant(), variant(name = "proRelease")), now)
        assertEquals("sample-android", values["projectName"])
        assertEquals("1.2.3", values["version"])
        assertEquals("20261130", values["yyyyMMdd"])
        assertEquals("0905", values["HHmm"])
        assertEquals("20261130-090507", values["yyyyMMdd-HHmmss"])
        assertEquals("2", values["count"])
        assertEquals("release", values["buildType"])
    }

    @Test
    fun zipValuesFallBackToProjectWhenNameBlank() {
        assertEquals("project", TemplateValues.zip("", emptyList(), now)["projectName"])
    }

    @Test
    fun entryValuesMapVariantFields() {
        val values = TemplateValues.entry(variant(), 3)
        assertEquals("appTwo", values["app"])
        assertEquals(":appTwo", values["modulePath"])
        assertEquals("freeRelease", values["variant"])
        assertEquals("free", values["flavors"])
        assertEquals("1.2.3", values["versionName"])
        assertEquals("10203", values["versionCode"])
        assertEquals("com.example.app", values["applicationId"])
        assertEquals("3", values["index"])
    }

    @Test
    fun entryValuesHandleMissingVersion() {
        val values = TemplateValues.entry(variant(versionName = "", versionCode = null), 1)
        assertEquals("unknown", values["versionName"])
        assertEquals("0", values["versionCode"])
    }

    @Test
    fun commonVersionIsMultiWhenDifferent() {
        assertEquals("multi", TemplateValues.commonVersion(listOf(variant(versionName = "1.0"), variant(versionName = "2.0"))))
        assertEquals("1.0", TemplateValues.commonVersion(listOf(variant(versionName = "1.0"), variant(versionName = "1.0"))))
        assertEquals("unknown", TemplateValues.commonVersion(emptyList()))
    }

    @Test
    fun flavorsAreJoinedWithDash() {
        val multi = variant(flavors = listOf("free", "oss"))
        assertEquals("free-oss", TemplateValues.entry(multi, 1)["flavors"])
    }
}
