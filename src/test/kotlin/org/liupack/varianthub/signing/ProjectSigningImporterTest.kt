package org.liupack.varianthub.signing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.ProjectSigningConfig

/**
 * @author LiuPack
 */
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
                    "appThree",
                    ProjectSigningConfig("release", "D:/keys/pda-release.jks", "appThree"),
                ),
            ),
        )
        assertEquals(1, profiles.size)
        val profile = profiles.single()
        assertEquals("appThree-release", profile.name)
        assertEquals("D:/keys/pda-release.jks", profile.storeFile)
        assertEquals("appThree", profile.keyAlias)
        assertEquals("AUTO", profile.storeType)
        assertFalse("导入不应记住口令", profile.rememberPassword)
    }

    @Test
    fun deduplicatesSameFileAndAliasAcrossModules() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app("appOne", ProjectSigningConfig("release", "D:/keys/shared.jks", "shared")),
                app("appTwo", ProjectSigningConfig("release", "d:/keys/SHARED.jks", "SHARED")),
            ),
        )
        assertEquals(1, profiles.size)
        assertEquals("appOne-release", profiles.single().name)
    }

    @Test
    fun keepsDifferentAliasesOnSameFile() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app(
                    "appOne",
                    ProjectSigningConfig("release", "D:/keys/shared.jks", "alpha"),
                    ProjectSigningConfig("beta", "D:/keys/shared.jks", "beta"),
                ),
            ),
        )
        assertEquals(2, profiles.size)
        assertEquals(setOf("alpha", "beta"), profiles.map { it.keyAlias }.toSet())
    }

    @Test
    fun skipsConfigsWithoutStoreFile() {
        val profiles = ProjectSigningImporter.importFrom(
            listOf(
                app(
                    "appOne",
                    ProjectSigningConfig("release", "", "alpha"),
                    ProjectSigningConfig("beta", "   ", "beta"),
                ),
            ),
        )
        assertTrue(profiles.isEmpty())
    }

    @Test
    fun returnsEmptyForAppsWithoutConfigs() {
        assertTrue(ProjectSigningImporter.importFrom(listOf(app("appOne"))).isEmpty())
    }
}
