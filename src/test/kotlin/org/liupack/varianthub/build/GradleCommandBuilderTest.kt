package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

/**
 * @author LiuPack
 */
class GradleCommandBuilderTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun root(windows: Boolean = true, withWrapper: Boolean = true): Pair<Path, GradleCommandBuilder> {
        val dir = tmp.newFolder().toPath()
        if (withWrapper) Files.createFile(dir.resolve(if (windows) "gradlew.bat" else "gradlew"))
        return dir to GradleCommandBuilder(windows)
    }

    private fun ready(result: GradleCommandResult): GradleCommand {
        assertTrue("期望 Ready，实际: " + result, result is GradleCommandResult.Ready)
        return (result as GradleCommandResult.Ready).command
    }

    private fun rejection(result: GradleCommandResult): GradleCommandFailure {
        assertTrue("期望 Rejected，实际: " + result, result is GradleCommandResult.Rejected)
        return (result as GradleCommandResult.Rejected).failure
    }

    @Test
    fun buildsFixedArguments() {
        val (dir, builder) = root()
        val command = ready(builder.build(GradleCommandRequest(dir, listOf(":appOne:assembleOssRelease"))))
        assertEquals(dir, command.workingDirectory)
        assertEquals("gradlew.bat", command.executable.fileName.toString())
        assertTrue(command.arguments.contains("--console=plain"))
        assertTrue(command.arguments.contains("--no-configuration-cache"))
        assertEquals(":appOne:assembleOssRelease", command.arguments.last())
        assertFalse(command.arguments.contains("--continue"))
    }

    @Test
    fun deduplicatesAndSortsTasks() {
        val (dir, builder) = root()
        val command = ready(
            builder.build(
                GradleCommandRequest(
                    gradleRoot = dir,
                    tasks = listOf(":appTwo:assembleXRelease", ":appOne:assembleARelease", ":appTwo:assembleXRelease"),
                ),
            ),
        )
        val tasks = command.arguments.filter { it.startsWith(":") }
        assertEquals(listOf(":appOne:assembleARelease", ":appTwo:assembleXRelease"), tasks)
    }

    @Test
    fun includesInitScriptAndSecretsFile() {
        val (dir, builder) = root()
        val init = dir.resolve("init.gradle")
        val secrets = dir.resolve("secrets.properties")
        val command = ready(
            builder.build(GradleCommandRequest(dir, listOf(":a:b"), initScript = init, secretsFile = secrets)),
        )
        val initIndex = command.arguments.indexOf("-I")
        assertTrue(initIndex >= 0)
        assertEquals(init.toString(), command.arguments[initIndex + 1])
        assertTrue(command.arguments.contains("-Pvh.secretsFile=" + secrets))
    }

    @Test
    fun addsOptionalFlags() {
        val (dir, builder) = root()
        val command = ready(
            builder.build(GradleCommandRequest(dir, listOf(":a:b"), continueOnFailure = true, offline = true)),
        )
        assertTrue(command.arguments.contains("--continue"))
        assertTrue(command.arguments.contains("--offline"))
    }

    @Test
    fun rejectsMissingWrapper() {
        val (dir, builder) = root(withWrapper = false)
        assertEquals(GradleCommandFailure.WRAPPER_MISSING, rejection(builder.build(GradleCommandRequest(dir, listOf(":a:b")))))
    }

    @Test
    fun rejectsMissingRoot() {
        val builder = GradleCommandBuilder(true)
        val missing = tmp.root.toPath().resolve("does-not-exist")
        assertEquals(GradleCommandFailure.ROOT_MISSING, rejection(builder.build(GradleCommandRequest(missing, listOf(":a:b")))))
    }

    @Test
    fun rejectsEmptyTaskList() {
        val (dir, builder) = root()
        assertEquals(GradleCommandFailure.NO_TASKS, rejection(builder.build(GradleCommandRequest(dir, listOf("  ")))))
    }

    @Test
    fun rejectsPasswordLikeExtraArguments() {
        val (dir, builder) = root()
        val request = GradleCommandRequest(
            gradleRoot = dir,
            tasks = listOf(":a:b"),
            extraArguments = "-Pandroid.injected.signing.store.password=abc",
        )
        assertEquals(GradleCommandFailure.FORBIDDEN_ARGUMENT, rejection(builder.build(request)))
    }

    @Test
    fun passesThroughInnocuousExtraArguments() {
        val (dir, builder) = root()
        val command = ready(
            builder.build(
                GradleCommandRequest(dir, listOf(":a:b"), extraArguments = "--stacktrace  --warning-mode all"),
            ),
        )
        assertTrue(command.arguments.contains("--stacktrace"))
        assertTrue(command.arguments.contains("--warning-mode"))
        assertTrue(command.arguments.contains("all"))
    }

    @Test
    fun usesPosixWrapperWhenNotWindows() {
        val (dir, builder) = root(windows = false)
        val command = ready(builder.build(GradleCommandRequest(dir, listOf(":a:b"))))
        assertEquals("gradlew", command.executable.fileName.toString())
    }

    @Test
    fun neverEmitsPasswordTokens() {
        val (dir, builder) = root()
        val command = ready(builder.build(GradleCommandRequest(dir, listOf(":a:b"))))
        val pattern = Regex("(pass(word)?|pwd|secret)", RegexOption.IGNORE_CASE)
        assertTrue(command.arguments.none { pattern.containsMatchIn(it) })
    }
}
