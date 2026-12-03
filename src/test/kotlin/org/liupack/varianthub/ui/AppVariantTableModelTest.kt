package org.liupack.varianthub.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File

/**
 * @author LiuPack
 */
class AppVariantTableModelTest {

    private fun variant(app: String, name: String, flavor: String, signed: Boolean = false) = ReleaseVariant(
        app = app,
        name = name,
        buildType = "release",
        flavors = listOf(flavor),
        displayName = name,
        assembleTask = ":$app:assemble$name",
        applicationId = "com.example.$app",
        versionName = "1.0",
        versionCode = 1,
        signedByProject = signed,
        buildFolder = File("build/$app"),
    )

    private val apps = listOf(
        AppTarget(
            modulePath = ":appOne",
            moduleName = "appOne",
            variants = listOf(
                variant("appOne", "ossRelease", "oss"),
                variant("appOne", "paidRelease", "paid"),
            ),
            existingSigningNames = emptyList(),
        ),
        AppTarget(
            modulePath = ":appTwo",
            moduleName = "appTwo",
            variants = listOf(variant("appTwo", "freeRelease", "free", signed = true)),
            existingSigningNames = emptyList(),
        ),
    )

    @Test
    fun exposesOneRowPerVariant() {
        val model = AppVariantTableModel(apps)
        assertEquals(3, model.rowCount)
        assertEquals(6, model.columnCount)
    }

    @Test
    fun selectingAcrossAppsUpdatesCount() {
        val model = AppVariantTableModel(apps)
        model.setSelected(model.selectedRows().firstOrNull() ?: return, true)
        model.toggle(0)
        assertTrue(model.selectedCount() >= 1)
        model.selectAllVisible(true)
        assertEquals(3, model.selectedCount())
        model.selectAllVisible(false)
        assertEquals(0, model.selectedCount())
    }

    @Test
    fun filterNarrowsVisibleRowsAndSelectAllRespectsFilter() {
        val model = AppVariantTableModel(apps)
        model.filter("appTwo")
        assertEquals(1, model.rowCount)
        model.selectAllVisible(true)
        assertEquals(1, model.selectedCount())
        model.filter("")
        assertEquals(3, model.rowCount)
    }

    @Test
    fun filterMatchesFlavor() {
        val model = AppVariantTableModel(apps)
        model.filter("paid")
        assertEquals(1, model.rowCount)
        assertEquals("paidRelease", model.getValueAt(0, 2))
    }

    @Test
    fun reportsSignedColumn() {
        val model = AppVariantTableModel(apps)
        assertEquals(org.liupack.varianthub.VariantHubBundle.message("table.variant.no"), model.getValueAt(0, 4))
        val selfRow = (0 until model.rowCount).first { model.getValueAt(it, 1) == "appTwo" }
        assertEquals(org.liupack.varianthub.VariantHubBundle.message("table.variant.yes"), model.getValueAt(selfRow, 4))
    }

    @Test
    fun selectionSurvivesFilterChange() {
        val model = AppVariantTableModel(apps)
        model.selectAllVisible(true)
        model.filter("appTwo")
        assertEquals(3, model.selectedCount())
        model.filter("appOne")
        assertEquals(3, model.selectedCount())
    }

    @Test
    fun togglingDeselects() {
        val model = AppVariantTableModel(apps)
        model.toggle(0)
        assertEquals(1, model.selectedCount())
        model.toggle(0)
        assertEquals(0, model.selectedCount())
        assertFalse(model.isSelected(model.selectedRows().firstOrNull() ?: return))
    }
}
