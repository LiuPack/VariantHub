package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.build.BuildResultKind

/**
 * @author LiuPack
 */
class PackingPlannerTest {

    private fun decide(
        result: BuildResultKind = BuildResultKind.SUCCESS,
        cancelled: Boolean = false,
        artifactCount: Int = 1,
        packPartial: Boolean = true,
        zipName: String = "bundle.zip",
    ) = PackingPlanner.decide(result, cancelled, artifactCount, packPartial, zipName)

    @Test
    fun packsOnFullSuccess() {
        val decision = decide()
        assertTrue(decision.shouldPack)
        assertEquals("bundle.zip", decision.zipName)
    }

    @Test
    fun packsSuccessfulSubsetWithPartialSuffix() {
        val decision = decide(result = BuildResultKind.FAILED)
        assertTrue(decision.shouldPack)
        assertEquals("bundle-partial.zip", decision.zipName)
    }

    @Test
    fun strictModeSkipsPackingWhenFailed() {
        val decision = decide(result = BuildResultKind.FAILED, packPartial = false)
        assertFalse(decision.shouldPack)
        assertEquals(PackingSkipReason.STRICT_MODE_FAILED, decision.skipReason)
    }

    @Test
    fun cancellingSkipsPacking() {
        val decision = decide(result = BuildResultKind.FAILED, cancelled = true)
        assertFalse(decision.shouldPack)
        assertEquals(PackingSkipReason.CANCELLED, decision.skipReason)
    }

    @Test
    fun noArtifactsSkipsPacking() {
        val decision = decide(artifactCount = 0)
        assertFalse(decision.shouldPack)
        assertEquals(PackingSkipReason.NO_ARTIFACTS, decision.skipReason)
    }

    @Test
    fun partialSuffixKeepsExtension() {
        val decision = decide(result = BuildResultKind.UNKNOWN, zipName = "sample-1.0.zip")
        assertEquals("sample-1.0-partial.zip", decision.zipName)
    }
}
