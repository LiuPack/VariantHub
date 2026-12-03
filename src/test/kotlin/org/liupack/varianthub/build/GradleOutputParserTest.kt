package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.model.TaskState

/**
 * @author LiuPack
 */
class GradleOutputParserTest {

    private fun parse(vararg lines: String): ParseResult {
        val parser = GradleOutputParser()
        parser.consumeAll(lines.toList())
        return parser.snapshot()
    }

    @Test
    fun parsesSuccessfulBuild() {
        val result = parse(
            "> Task :appOne:preBuild",
            "> Task :appOne:assembleOssRelease",
            "",
            "BUILD SUCCESSFUL in 12s",
        )
        assertEquals(BuildResultKind.SUCCESS, result.result)
        assertEquals(TaskState.SUCCESS, result.taskStates[":appOne:assembleOssRelease"])
        assertFalse(result.hasFailures)
        assertEquals(2, result.successfulTaskCount)
    }

    @Test
    fun parsesUpToDateFromCacheSkipped() {
        val result = parse(
            "> Task :a:compileA UP-TO-DATE",
            "> Task :a:compileB FROM-CACHE",
            "> Task :a:noSource NO-SOURCE",
            "> Task :a:disabled SKIPPED",
        )
        assertEquals(TaskState.UP_TO_DATE, result.taskStates[":a:compileA"])
        assertEquals(TaskState.FROM_CACHE, result.taskStates[":a:compileB"])
        assertEquals(TaskState.SKIPPED, result.taskStates[":a:noSource"])
        assertEquals(TaskState.SKIPPED, result.taskStates[":a:disabled"])
    }

    @Test
    fun failedOverridesEarlierSuccess() {
        val result = parse("> Task :a:assemble", "> Task :a:assemble FAILED", "BUILD FAILED in 3s")
        assertEquals(TaskState.FAILED, result.taskStates[":a:assemble"])
        assertEquals(BuildResultKind.FAILED, result.result)
        assertTrue(result.hasFailures)
        assertEquals(listOf(":a:assemble"), result.failedTasks)
    }

    @Test
    fun collectsMultipleFailuresWithContinue() {
        val result = parse(
            "> Task :appOne:assembleOssRelease FAILED",
            "> Task :appThree:assembleFreeRelease FAILED",
            "> Task :appTwo:assembleOssRelease",
            "BUILD FAILED in 30s",
        )
        assertEquals(2, result.failedTasks.size)
        assertEquals(TaskState.SUCCESS, result.taskStates[":appTwo:assembleOssRelease"])
        assertTrue(result.hasFailures)
    }

    @Test
    fun handlesWindowsLineEndings() {
        val result = parse("> Task :a:assembleOssRelease \r", "BUILD SUCCESSFUL in 1s\r")
        assertEquals(TaskState.SUCCESS, result.taskStates[":a:assembleOssRelease"])
        assertEquals(BuildResultKind.SUCCESS, result.result)
    }

    @Test
    fun ignoresNoiseLines() {
        val result = parse(
            "Starting a Gradle Daemon",
            "Calculating task graph as no cached configuration is available",
            "> Task :a:foo SOME-UNKNOWN-STATUS",
            "Deprecated Gradle features were used in this build",
        )
        assertTrue(result.taskStates.isEmpty())
        assertEquals(BuildResultKind.UNKNOWN, result.result)
    }

    @Test
    fun handlesEmptyInput() {
        val result = parse()
        assertTrue(result.taskStates.isEmpty())
        assertEquals(BuildResultKind.UNKNOWN, result.result)
        assertFalse(result.hasFailures)
    }

    @Test
    fun parsesTaskWithoutLeadingColon() {
        val result = parse("> Task assembleRootRelease", "BUILD SUCCESSFUL")
        assertEquals(TaskState.SUCCESS, result.taskStates["assembleRootRelease"])
    }
}
