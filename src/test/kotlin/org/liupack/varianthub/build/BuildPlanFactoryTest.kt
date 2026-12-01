package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.discovery.IssueSeverity
import org.liupack.varianthub.model.ReleaseVariant
import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.signing.SecretKeys
import org.liupack.varianthub.signing.StoredSecret
import java.io.File
import java.time.ZonedDateTime

class BuildPlanFactoryTest {

    private val now = ZonedDateTime.parse("2026-11-30T11:30:00+08:00")
    private val baseDir = File("D:/WorkFace/szpos-android")

    private fun variant(
        app: String = "appPos",
        modulePath: String = ":appPos",
        name: String = "aliRelease",
        versionName: String = "3.4.36",
    ) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = listOf(name.removeSuffix("Release")),
        displayName = name,
        assembleTask = "$modulePath:assemble" + name.replaceFirstChar { it.uppercaseChar() },
        applicationId = "com.ystpay.$app",
        versionName = versionName,
        versionCode = 1,
        signedByProject = false,
        buildFolder = File("build/$app"),
        modulePath = modulePath,
    )

    private val profile = SigningProfile(
        id = "p1",
        name = "szpos-release",
        storeFile = "keys/szpos_release.jks",
        keyAlias = "SZPOS",
        storeType = "JKS",
    )

    private fun plan(
        selected: List<ReleaseVariant> = listOf(variant()),
        choices: Map<String, SigningChoice> = mapOf(":appPos" to SigningChoice.Plugin("p1")),
        profiles: List<SigningProfile> = listOf(profile),
        passwords: Map<String, StoredSecret> = mapOf("p1" to StoredSecret("store-pass", "key-pass")),
        entryTemplate: String = "{app}-{variant}-{versionName}.apk",
        groupByApp: Boolean = false,
    ) = BuildPlanFactory.create(
        projectName = "szpos-android",
        selected = selected,
        choices = choices,
        profiles = profiles,
        passwords = passwords,
        baseDir = baseDir,
        zipTemplate = "{projectName}-{version}-{yyyyMMdd}.zip",
        entryTemplate = entryTemplate,
        now = now,
        groupByApp = groupByApp,
    )

    @Test
    fun buildsInjectionAndSecretsForPluginChoice() {
        val outcome = plan()
        assertTrue("期望 Ready，实际: " + outcome, outcome is BuildPlanOutcome.Ready)
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf(":appPos:assembleAliRelease"), built.tasks)
        assertEquals(1, built.injections.size)
        val injection = built.injections.single()
        assertEquals(":appPos", injection.modulePath)
        assertEquals("appPos", injection.secretKey)
        assertEquals("SZPOS", injection.keyAlias)
        assertEquals("JKS", injection.storeType)
        assertTrue("keystore 路径应解析为绝对且用正斜杠", injection.storeFile.contains("keys/szpos_release.jks"))
        assertEquals("store-pass", built.secrets[SecretKeys.storePasswordKey(":appPos")])
        assertEquals("key-pass", built.secrets[SecretKeys.keyPasswordKey(":appPos")])
    }

    @Test
    fun projectChoiceProducesNoInjection() {
        val outcome = plan(choices = mapOf(":appPos" to SigningChoice.Project))
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertTrue(built.injections.isEmpty())
        assertTrue(built.secrets.isEmpty())
    }

    @Test
    fun unsignedChoiceProducesNoInjection() {
        val outcome = plan(choices = mapOf(":appPos" to SigningChoice.Unsigned))
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertTrue(built.injections.isEmpty())
    }

    @Test
    fun marksUnsignedModulesInPlan() {
        val outcome = plan(choices = mapOf(":appPos" to SigningChoice.Unsigned))
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(setOf(":appPos"), built.allowUnsignedModulePaths)
        assertTrue("未签名模式不应注入签名", built.injections.isEmpty())
    }

    @Test
    fun projectChoiceLeavesUnsignedModulesEmpty() {
        val built = (plan(choices = mapOf(":appPos" to SigningChoice.Project)) as BuildPlanOutcome.Ready).plan
        assertTrue(built.allowUnsignedModulePaths.isEmpty())
    }

    @Test
    fun rejectsMissingProfile() {
        val outcome = plan(profiles = emptyList())
        assertTrue(outcome is BuildPlanOutcome.Rejected)
        val issues = (outcome as BuildPlanOutcome.Rejected).issues
        assertEquals(IssueSeverity.ERROR, issues.single().severity)
    }

    @Test
    fun rejectsMissingPassword() {
        val outcome = plan(passwords = emptyMap())
        assertTrue(outcome is BuildPlanOutcome.Rejected)
        assertEquals(
            org.liupack.varianthub.VariantHubBundle.message("plan.passwordMissing", profile.name),
            (outcome as BuildPlanOutcome.Rejected).issues.single().message,
        )
    }

    @Test
    fun rejectsMissingAlias() {
        val outcome = plan(profiles = listOf(profile.copy(keyAlias = "")))
        assertTrue(outcome is BuildPlanOutcome.Rejected)
        val messages = (outcome as BuildPlanOutcome.Rejected).issues.map { it.message }
        assertTrue(messages.any { it.contains("alias") })
    }

    @Test
    fun sortsAndDeduplicatesTasks() {
        val outcome = plan(
            selected = listOf(
                variant(app = "appSelf", modulePath = ":appSelf", name = "TongYongRelease"),
                variant(app = "appPos", modulePath = ":appPos", name = "wxRelease"),
            ),
            choices = mapOf(":appPos" to SigningChoice.Project, ":appSelf" to SigningChoice.Project),
        )
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf(":appPos:assembleWxRelease", ":appSelf:assembleTongYongRelease"), built.tasks)
    }

    @Test
    fun makesEntryNamesUnique() {
        val outcome = plan(
            selected = listOf(variant(name = "aliRelease"), variant(name = "wxRelease")),
            entryTemplate = "{app}.apk",
        )
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf("appPos.apk", "appPos-2.apk"), built.entryNames)
    }

    @Test
    fun rendersZipNameFromTemplate() {
        val built = (plan() as BuildPlanOutcome.Ready).plan
        assertEquals("szpos-android-3.4.36-20261130.zip", built.zipName)
    }

    @Test
    fun groupsEntriesByAppWhenRequested() {
        val outcome = plan(groupByApp = true)
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf("appPos/appPos-aliRelease-3.4.36.apk"), built.entryNames)
    }

    @Test
    fun leavesTemplateWithSlashUntouched() {
        val outcome = plan(entryTemplate = "{app}/{variant}.apk", groupByApp = true)
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf("appPos/aliRelease.apk"), built.entryNames)
    }

    @Test
    fun rejectsEmptySelection() {
        val outcome = plan(selected = emptyList())
        assertTrue(outcome is BuildPlanOutcome.Rejected)
        assertFalse((outcome as BuildPlanOutcome.Rejected).issues.isEmpty())
    }
}
