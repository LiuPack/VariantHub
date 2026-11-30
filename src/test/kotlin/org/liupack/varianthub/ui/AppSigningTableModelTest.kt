package org.liupack.varianthub.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.SigningChoice
import org.liupack.varianthub.model.SigningProfile

class AppSigningTableModelTest {

    private val modes = listOf("使用指定 profile", "复用项目 release 签名", "允许未签名")

    private val apps = listOf(
        AppTarget(modulePath = ":appPos", moduleName = "appPos", variants = emptyList(), existingSigningNames = emptyList()),
        AppTarget(modulePath = ":appPda", moduleName = "appPda", variants = emptyList(), existingSigningNames = listOf("release")),
    )

    private fun settingsWithProfile(): SigningSettings = SigningSettings().apply {
        profiles += SigningProfile(id = "p1", name = "szpos-release", storeFile = "D:/k.jks", keyAlias = "SZPOS")
    }

    @Test
    fun defaultsToProjectSigning() {
        val settings = SigningSettings()
        val model = AppSigningTableModel(apps, settings, modes)
        assertEquals(2, model.rowCount)
        assertEquals("复用项目 release 签名", model.getValueAt(0, 1))
        assertEquals("appPos", model.getValueAt(0, 0))
    }

    @Test
    fun switchingModeToPluginPicksFirstProfile() {
        val settings = settingsWithProfile()
        val model = AppSigningTableModel(apps, settings, modes)
        model.setValueAt(modes[0], 0, 1)
        val choice = settings.choiceByModule[":appPos"]
        assertTrue(choice is SigningChoice.Plugin)
        assertEquals("p1", (choice as SigningChoice.Plugin).profileId)
        assertEquals("szpos-release", model.getValueAt(0, 2))
    }

    @Test
    fun switchingModeToUnsigned() {
        val settings = settingsWithProfile()
        val model = AppSigningTableModel(apps, settings, modes)
        model.setValueAt(modes[2], 0, 1)
        assertEquals(SigningChoice.Unsigned, settings.choiceByModule[":appPos"])
    }

    @Test
    fun choosingProfileByNameBindsProfileId() {
        val settings = settingsWithProfile()
        val model = AppSigningTableModel(apps, settings, modes)
        model.setValueAt("szpos-release", 1, 2)
        val choice = settings.choiceByModule[":appPda"]
        assertTrue(choice is SigningChoice.Plugin)
        assertEquals("p1", (choice as SigningChoice.Plugin).profileId)
    }

    @Test
    fun appColumnIsReadOnly() {
        val model = AppSigningTableModel(apps, SigningSettings(), modes)
        assertFalse(model.isCellEditable(0, 0))
        assertTrue(model.isCellEditable(0, 1))
        assertTrue(model.isCellEditable(0, 2))
    }

    @Test
    fun profileOptionsFollowSettings() {
        val settings = settingsWithProfile()
        settings.profiles += SigningProfile(id = "p2", name = "other", storeFile = "D:/o.jks", keyAlias = "O")
        assertEquals(listOf("szpos-release", "other"), AppSigningTableModel(apps, settings, modes).profileOptions())
    }
}
