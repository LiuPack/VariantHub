package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class NameTemplateTest {

    private val zipValues = mapOf(
        "projectName" to "sample-android",
        "version" to "1.2.3",
        "buildType" to "release",
        "yyyyMMdd" to "20261130",
        "HHmm" to "1130",
        "yyyyMMdd-HHmmss" to "20261130-113005",
        "count" to "3",
    )

    private val entryValues = mapOf(
        "app" to "appTwo",
        "modulePath" to ":appTwo",
        "variant" to "freeRelease",
        "flavors" to "free",
        "buildType" to "release",
        "versionName" to "1.2.3",
        "versionCode" to "10203",
        "applicationId" to "com.example.app",
        "index" to "1",
    )

    @Test
    fun rendersZipNameWithVariables() {
        val result = NameTemplate.renderZip("{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip", zipValues)
        assertEquals(TemplateResult.Rendered("sample-android-1.2.3-20261130-1130.zip"), result)
    }

    @Test
    fun appendsZipExtensionWhenMissing() {
        val result = NameTemplate.renderZip("{projectName}-{count}", zipValues)
        assertEquals(TemplateResult.Rendered("sample-android-3.zip"), result)
    }

    @Test
    fun doesNotDuplicateZipExtension() {
        val result = NameTemplate.renderZip("{projectName}.ZIP", zipValues)
        assertEquals(TemplateResult.Rendered("sample-android.ZIP"), result)
    }

    @Test
    fun reportsUnknownZipVariableWithAvailableList() {
        val result = NameTemplate.renderZip("{projectName}-{nope}.zip", zipValues)
        assertTrue(result is TemplateResult.UnknownVariables)
        val unknown = result as TemplateResult.UnknownVariables
        assertEquals(listOf("nope"), unknown.unknown)
        assertEquals(TemplateVariables.ZIP, unknown.available)
    }

    @Test
    fun rendersEntryName() {
        val result = NameTemplate.renderEntry("{app}-{variant}-{versionName}.apk", entryValues)
        assertEquals(TemplateResult.Rendered("appTwo-freeRelease-1.2.3.apk"), result)
    }

    @Test
    fun reportsUnknownEntryVariable() {
        val result = NameTemplate.renderEntry("{app}-{bogus}.apk", entryValues)
        assertEquals(listOf("bogus"), (result as TemplateResult.UnknownVariables).unknown)
    }

    @Test
    fun supportsFlattenedEntryLayout() {
        val result = NameTemplate.renderEntry("{app}/{variant}.apk", entryValues)
        assertEquals(TemplateResult.Rendered("appTwo/freeRelease.apk"), result)
    }
}
