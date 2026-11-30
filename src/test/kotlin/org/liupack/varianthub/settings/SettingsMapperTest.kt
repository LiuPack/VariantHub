package org.liupack.varianthub.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.ReleaseVariant
import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile
import org.liupack.varianthub.model.ZipCompression
import org.liupack.varianthub.ui.BuildOutputSettings
import org.liupack.varianthub.ui.SigningSettings
import java.io.File

class SettingsMapperTest {

    private fun variant(app: String, name: String) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = listOf(name.removeSuffix("Release")),
        displayName = name,
        assembleTask = ":$app:assemble" + name.replaceFirstChar { it.uppercaseChar() },
        applicationId = "com.example",
        versionName = "1.0",
        versionCode = 1,
        signedByProject = false,
        buildFolder = File("build/$app"),
        modulePath = ":$app",
    )

    private fun discovery(vararg apps: String) = DiscoveryResult(
        apps = apps.map { app ->
            AppTarget(
                modulePath = ":$app",
                moduleName = app,
                variants = listOf(variant(app, "aliRelease")),
                existingSigningNames = emptyList(),
            )
        },
        issues = emptyList(),
    )

    private val profile = SigningProfile(
        id = "p1",
        name = "szpos-release",
        storeFile = "keys/release.jks",
        storeType = "JKS",
        keyAlias = "SZPOS",
        v1 = true,
        v2 = false,
        rememberPassword = true,
    )

    @Test
    fun roundTripsOutputSettingsAndProfiles() {
        val state = VariantHubSettings.Snapshot()
        val output = BuildOutputSettings(
            outputDir = "build/varianthub",
            zipNameTemplate = "{projectName}-{count}.zip",
            entryNameTemplate = "{variant}.apk",
            continueOnFailure = false,
            packPartial = false,
            includeMappings = true,
            includeChecksums = true,
            compression = ZipCompression.DEFLATED,
            offline = true,
            extraGradleArgs = "--stacktrace",
        )
        val signing = SigningSettings().apply {
            profiles += profile
            choiceByModule[":appPos"] = SigningChoice.Plugin("p1")
            choiceByModule[":appSelf"] = SigningChoice.Project
            choiceByModule[":appPda"] = SigningChoice.Unsigned
        }
        SettingsMapper.write(state, output, signing, setOf(":appPos:assembleAliRelease"), discovery("appPos", "appSelf", "appPda"))

        val restoredOutput = BuildOutputSettings()
        val restoredSigning = SigningSettings()
        SettingsMapper.read(state, discovery("appPos", "appSelf", "appPda"), restoredOutput, restoredSigning)

        assertEquals(output.zipNameTemplate, restoredOutput.zipNameTemplate)
        assertEquals(output.entryNameTemplate, restoredOutput.entryNameTemplate)
        assertEquals(output.outputDir, restoredOutput.outputDir)
        assertEquals(false, restoredOutput.continueOnFailure)
        assertEquals(false, restoredOutput.packPartial)
        assertTrue(restoredOutput.includeMappings)
        assertTrue(restoredOutput.includeChecksums)
        assertEquals(ZipCompression.DEFLATED, restoredOutput.compression)
        assertTrue(restoredOutput.offline)
        assertEquals("--stacktrace", restoredOutput.extraGradleArgs)

        assertEquals(1, restoredSigning.profiles.size)
        val restoredProfile = restoredSigning.profiles.single()
        assertEquals("p1", restoredProfile.id)
        assertEquals("keys/release.jks", restoredProfile.storeFile)
        assertEquals("SZPOS", restoredProfile.keyAlias)
        assertEquals(false, restoredProfile.v2)

        assertEquals(SigningChoice.Plugin("p1"), restoredSigning.choiceByModule[":appPos"])
        assertEquals(SigningChoice.Project, restoredSigning.choiceByModule[":appSelf"])
        assertEquals(SigningChoice.Unsigned, restoredSigning.choiceByModule[":appPda"])
    }

    @Test
    fun blankStateFallsBackToDefaults() {
        val state = VariantHubSettings.Snapshot().apply {
            zipNameTemplate = ""
            entryNameTemplate = ""
            compression = "NOT-A-TYPE"
        }
        val output = BuildOutputSettings()
        SettingsMapper.read(state, discovery("appPos"), output, SigningSettings())
        assertEquals(VariantHubSettings.DEFAULT_ZIP_TEMPLATE, output.zipNameTemplate)
        assertEquals(VariantHubSettings.DEFAULT_ENTRY_TEMPLATE, output.entryNameTemplate)
        assertEquals(ZipCompression.STORED, output.compression)
    }

    @Test
    fun prunesSelectionsForUnknownVariants() {
        val state = VariantHubSettings.Snapshot()
        val signing = SigningSettings()
        SettingsMapper.write(
            state,
            BuildOutputSettings(),
            signing,
            setOf(":appPos:assembleAliRelease", ":ghost:assembleXRelease"),
            discovery("appPos"),
        )
        assertEquals(1, state.selections.size)
        assertEquals(":appPos", state.selections.single().modulePath)
        assertEquals(listOf("aliRelease"), state.selections.single().variants)
    }

    @Test
    fun restoresOnlyValidSelectionKeys() {
        val state = VariantHubSettings.Snapshot().apply {
            selections = mutableListOf(
                VariantHubSettings.SelectionState().apply {
                    modulePath = ":appPos"
                    variants = mutableListOf("aliRelease", "goneRelease")
                },
                VariantHubSettings.SelectionState().apply {
                    modulePath = ":removedModule"
                    variants = mutableListOf("aliRelease")
                },
            )
        }
        val restored = SettingsMapper.selectedTasksFrom(state, discovery("appPos"))
        assertEquals(setOf(":appPos:assembleAliRelease"), restored)
    }

    @Test
    fun pluginModeWithoutProfileFallsBackToProject() {
        val state = VariantHubSettings.Snapshot().apply {
            appSigning = mutableListOf(
                VariantHubSettings.AppSigningState().apply {
                    modulePath = ":appPos"
                    mode = "PLUGIN"
                    profileId = ""
                },
            )
        }
        val signing = SigningSettings()
        SettingsMapper.read(state, discovery("appPos"), BuildOutputSettings(), signing)
        assertEquals(SigningChoice.Project, signing.choiceByModule[":appPos"])
    }

    @Test
    fun dropsSigningEntriesForUnknownModules() {
        val state = VariantHubSettings.Snapshot().apply {
            appSigning = mutableListOf(
                VariantHubSettings.AppSigningState().apply { modulePath = ":gone"; mode = "UNSIGNED" },
            )
        }
        val signing = SigningSettings()
        SettingsMapper.read(state, discovery("appPos"), BuildOutputSettings(), signing)
        assertTrue(signing.choiceByModule.isEmpty())
        assertNull(signing.choiceByModule[":gone"])
    }
}
