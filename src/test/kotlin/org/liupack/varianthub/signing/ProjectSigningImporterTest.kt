package org.liupack.varianthub.signing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.ProjectSigningConfig

class ProjectSigningImporterTest {

    private fun app(module: String, vararg configs: ProjectSigningConfig) = AppTarget(
        modulePath = ":$module",
        moduleName = module,
        variants = emptyList(),
        existingSigningNames = configs.map { it.name },
        projectSigningConfigs = configs.toList(),
    )

    @Test
    fun importsPathAndAliasOnly() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app(
                    "appPda",
                    ProjectSigningConfig("release", "D:/keys/pda-release.jks", "pda"),
                ),
            ),
        )
        assertEquals(1, profiles.size)
        val profile = profiles.single()
        assertEquals("appPda-release", profile.name)
        assertEquals("D:/keys/pda-release.jks", profile.storeFile)
        assertEquals("pda", profile.keyAlias)
        assertEquals("AUTO", profile.storeType)
        assertFalse("导入不应记住口令", profile.rememberPassword)
    }

    @Test
    fun deduplicatesSameFileAndAliasAcrossModules() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app("appPos", ProjectSigningConfig("release", "D:/keys/shared.jks", "shared")),
                app("appSelf", ProjectSigningConfig("release", "d:/keys/SHARED.jks", "SHARED")),
            ),
        )
        assertEquals(1, profiles.size)
        assertEquals("appPos-release", profiles.single().name)
    }

    @Test
    fun keepsDifferentAliasesOnSameFile() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app(
                    "appPos",
                    ProjectSigningConfig("release", "D:/keys/shared.jks", "ali"),
                    ProjectSigningConfig("wx", "D:/keys/shared.jks", "wx"),
                ),
            ),
        )
        assertEquals(2, profiles.size)
        assertEquals(setOf("ali", "wx"), profiles.map { it.keyAlias }.toSet())
    }

    @Test
    fun skipsConfigsWithoutStoreFile() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app(
                    "appPos",
                    ProjectSigningConfig("release", "", "ali"),
                    ProjectSigningConfig("wx", "   ", "wx"),
                ),
            ),
        )
        assertTrue(profiles.isEmpty())
    }

    @Test
    fun returnsEmptyForAppsWithoutConfigs() {
        assertTrue(ProjectSigningImporter.importFrom(listOf(app("appPos"))).isEmpty())
    }
}
