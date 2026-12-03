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

/**
 * @author LiuPack
 */
class BuildPlanFactoryTest {

    private val now = ZonedDateTime.parse("2026-11-30T11:30:00+08:00")
    private val baseDir = File("D:/samples/sample-android")

    private fun variant(
        app: String = "appOne",
        modulePath: String = ":appOne",
        name: String = "ossRelease",
        versionName: String = "1.2.3",
    ) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = listOf(name.removeSuffix("Release")),
        displayName = name,
        assembleTask = "$modulePath:assemble" + name.replaceFirstChar { it.uppercaseChar() },
        applicationId = "com.example.$app",
        versionName = versionName,
        versionCode = 1,
        signedByProject = false,
        buildFolder = File("build/$app"),
        modulePath = modulePath,
    )

    private val profile = SigningProfile(
        id = "p1",
        name = "sample-release",
        storeFile = "keys/sample_release.jks",
        keyAlias = "SAMPLE",
        storeType = "JKS",
    )

    private fun plan(
        selected: List<ReleaseVariant> = listOf(variant()),
        choices: Map<String, SigningChoice> = mapOf(":appOne" to SigningChoice.Plugin("p1")),
        profiles: List<SigningProfile> = listOf(profile),
        passwords: Map<String, StoredSecret> = mapOf("p1" to StoredSecret("store-pass", "key-pass")),
        entryTemplate: String = "{app}-{variant}-{versionName}.apk",
        groupByApp: Boolean = false,
    ) = BuildPlanFactory.create(
        projectName = "sample-android",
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
        assertEquals(listOf(":appOne:assembleOssRelease"), built.tasks)
        assertEquals(1, built.injections.size)
        val injection = built.injections.single()
        assertEquals(":appOne", injection.modulePath)
        assertEquals("appOne", injection.secretKey)
        assertEquals("SAMPLE", injection.keyAlias)
        assertEquals("JKS", injection.storeType)
        assertTrue("keystore 路径应解析为绝对且用正斜杠", injection.storeFile.contains("keys/sample_release.jks"))
        assertEquals("store-pass", built.secrets[SecretKeys.storePasswordKey(":appOne")])
        assertEquals("key-pass", built.secrets[SecretKeys.keyPasswordKey(":appOne")])
    }

    @Test
    fun projectChoiceProducesNoInjection() {
        val outcome = plan(choices = mapOf(":appOne" to SigningChoice.Project))
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertTrue(built.injections.isEmpty())
        assertTrue(built.secrets.isEmpty())
    }

    @Test
    fun unsignedChoiceProducesNoInjection() {
        val outcome = plan(choices = mapOf(":appOne" to SigningChoice.Unsigned))
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertTrue(built.injections.isEmpty())
    }

    @Test
    fun marksUnsignedModulesInPlan() {
        val outcome = plan(choices = mapOf(":appOne" to SigningChoice.Unsigned))
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(setOf(":appOne"), built.allowUnsignedModulePaths)
        assertTrue("未签名模式不应注入签名", built.injections.isEmpty())
    }

    @Test
    fun projectChoiceLeavesUnsignedModulesEmpty() {
        val built = (plan(choices = mapOf(":appOne" to SigningChoice.Project)) as BuildPlanOutcome.Ready).plan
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
                variant(app = "appTwo", modulePath = ":appTwo", name = "freeRelease"),
                variant(app = "appOne", modulePath = ":appOne", name = "proRelease"),
            ),
            choices = mapOf(":appOne" to SigningChoice.Project, ":appTwo" to SigningChoice.Project),
        )
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf(":appOne:assembleProRelease", ":appTwo:assembleFreeRelease"), built.tasks)
    }

    @Test
    fun keepsEntryNamesDistinctForSameVariantNameAcrossApps() {
        val built = (
            plan(
                selected = listOf(
                    variant(app = "appOne", modulePath = ":appOne", name = "freeRelease"),
                    variant(app = "appTwo", modulePath = ":appTwo", name = "freeRelease"),
                ),
                choices = mapOf(":appOne" to SigningChoice.Project, ":appTwo" to SigningChoice.Project),
            ) as BuildPlanOutcome.Ready
            ).plan
        assertEquals(2, built.entryNames.distinct().size)
        assertTrue(built.entryNames.all { it.contains("freeRelease") })
    }

    @Test
    fun makesEntryNamesUnique() {
        val outcome = plan(
            selected = listOf(variant(name = "ossRelease"), variant(name = "proRelease")),
            entryTemplate = "{app}.apk",
        )
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf("appOne.apk", "appOne-2.apk"), built.entryNames)
    }

    @Test
    fun rendersZipNameFromTemplate() {
        val built = (plan() as BuildPlanOutcome.Ready).plan
        assertEquals("sample-android-1.2.3-20261130.zip", built.zipName)
    }

    @Test
    fun groupsEntriesByAppWhenRequested() {
        val outcome = plan(groupByApp = true)
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf("appOne/appOne-ossRelease-1.2.3.apk"), built.entryNames)
    }

    @Test
    fun leavesTemplateWithSlashUntouched() {
        val outcome = plan(entryTemplate = "{app}/{variant}.apk", groupByApp = true)
        val built = (outcome as BuildPlanOutcome.Ready).plan
        assertEquals(listOf("appOne/ossRelease.apk"), built.entryNames)
    }

    @Test
    fun rejectsEmptySelection() {
        val outcome = plan(selected = emptyList())
        assertTrue(outcome is BuildPlanOutcome.Rejected)
        assertFalse((outcome as BuildPlanOutcome.Rejected).issues.isEmpty())
    }
}
