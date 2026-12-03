package org.liupack.varianthub.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.discovery.DiscoveryResult
import org.liupack.varianthub.discovery.Issue
import org.liupack.varianthub.discovery.IssueSeverity
import org.liupack.varianthub.model.AppTarget
import org.liupack.varianthub.model.ReleaseVariant
import java.io.File

/**
 * @author LiuPack
 */
class DiscoverySummaryPanelTest {

    private fun target(name: String) = AppTarget(
        modulePath = ":$name",
        moduleName = name,
        variants = listOf(
            ReleaseVariant(
                app = name,
                name = "paidRelease",
                buildType = "release",
                flavors = listOf("paid"),
                displayName = "paidRelease",
                assembleTask = ":$name:assemblePaidRelease",
                applicationId = "com.example",
                versionName = "1.0",
                versionCode = 1,
                signedByProject = false,
                buildFolder = File("build/$name"),
            ),
        ),
        existingSigningNames = emptyList(),
    )

    @Test
    fun rendersAppsVariantsAndTasks() {
        val text = DiscoverySummaryPanel.buildText(DiscoveryResult(listOf(target("appOne"), target("appThree")), emptyList()))
        assertTrue(text.contains("appOne"))
        assertTrue(text.contains("appThree"))
        assertTrue(text.contains(":appOne:assemblePaidRelease"))
    }

    @Test
    fun rendersIssuesWithSeverityTags() {
        val text = DiscoverySummaryPanel.buildText(
            DiscoveryResult(emptyList(), listOf(Issue(IssueSeverity.ERROR, "未同步"))),
        )
        val tag = org.liupack.varianthub.VariantHubBundle.message("discovery.severity.error")
        assertTrue("应包含本地化的错误标记，实际: " + text, text.contains("[" + tag + "]"))
        assertTrue(text.contains("未同步"))
    }

    @Test
    fun rendersEmptyStateHint() {
        val text = DiscoverySummaryPanel.buildText(DiscoveryResult(emptyList(), emptyList()))
        assertTrue(text.isNotBlank())
    }
}
