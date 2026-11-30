package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NameTemplateTest {

    private val zipValues = mapOf(
        "projectName" to "szpos-android",
        "version" to "3.5.10",
        "buildType" to "release",
        "yyyyMMdd" to "20261130",
        "HHmm" to "1130",
        "yyyyMMdd-HHmmss" to "20261130-113005",
        "count" to "3",
    )

    private val entryValues = mapOf(
        "app" to "appSelf",
        "modulePath" to ":appSelf",
        "variant" to "TongYongRelease",
        "flavors" to "TongYong",
        "buildType" to "release",
        "versionName" to "3.5.10",
        "versionCode" to "11301137",
        "applicationId" to "com.ystpay.self",
        "index" to "1",
    )

    @Test
    fun rendersZipNameWithVariables() {
        val result = NameTemplate.renderZip("{projectName}-{version}-{yyyyMMdd}-{HHmm}.zip", zipValues)
        assertEquals(TemplateResult.Rendered("szpos-android-3.5.10-20261130-1130.zip"), result)
    }

    @Test
    fun appendsZipExtensionWhenMissing() {
        val result = NameTemplate.renderZip("{projectName}-{count}", zipValues)
        assertEquals(TemplateResult.Rendered("szpos-android-3.zip"), result)
    }

    @Test
    fun doesNotDuplicateZipExtension() {
        val result = NameTemplate.renderZip("{projectName}.ZIP", zipValues)
        assertEquals(TemplateResult.Rendered("szpos-android.ZIP"), result)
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
        assertEquals(TemplateResult.Rendered("appSelf-TongYongRelease-3.5.10.apk"), result)
    }

    @Test
    fun reportsUnknownEntryVariable() {
        val result = NameTemplate.renderEntry("{app}-{bogus}.apk", entryValues)
        assertEquals(listOf("bogus"), (result as TemplateResult.UnknownVariables).unknown)
    }

    @Test
    fun supportsFlattenedEntryLayout() {
        val result = NameTemplate.renderEntry("{app}/{variant}.apk", entryValues)
        assertEquals(TemplateResult.Rendered("appSelf/TongYongRelease.apk"), result)
    }
}
