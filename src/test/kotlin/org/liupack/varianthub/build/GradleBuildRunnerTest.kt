package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.liupack.varianthub.util.Redactor
import java.nio.file.Files
import java.nio.file.Path

/**
 * @author LiuPack
 */
class GradleBuildRunnerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")

    private fun javaExecutable(): Path {
        val name = if (isWindows) "java.exe" else "java"
        return Path.of(System.getProperty("java.home"), "bin", name)
    }

    @Test
    fun runsProcessStreamsOutputAndWritesLog() {
        val dir = tmp.newFolder().toPath()
        val logFile = dir.resolve("logs").resolve("build-test.log")
        val collected = mutableListOf<String>()
        val listener = object : BuildOutputListener {
            override fun onLine(line: String) {
                collected += line
            }
        }

        val result = GradleBuildRunner().run(
            command = GradleCommand(dir, javaExecutable(), listOf("-version")),
            logFile = logFile,
            redactor = Redactor(),
            cancellation = BuildCancellation(),
            listener = listener,
        )

        assertTrue("期望 Completed，实际: " + result, result is BuildRunResult.Completed)
        val completed = result as BuildRunResult.Completed
        assertEquals(0, completed.exitCode)
        assertFalse(completed.cancelled)
        assertTrue(Files.isRegularFile(logFile))
        assertTrue("应捕获到进程输出", collected.isNotEmpty())
        assertTrue("日志应包含进程输出", Files.readAllLines(logFile).isNotEmpty())
    }

    @Test
    fun reportsFailedToStartForMissingExecutable() {
        val dir = tmp.newFolder().toPath()
        val result = GradleBuildRunner().run(
            command = GradleCommand(dir, dir.resolve("no-such-binary"), listOf("--version")),
            logFile = dir.resolve("build.log"),
            redactor = Redactor(),
            cancellation = BuildCancellation(),
            listener = object : BuildOutputListener {},
        )
        assertTrue("期望 FailedToStart，实际: " + result, result is BuildRunResult.FailedToStart)
    }

    @Test
    fun cancellingKillsRunningProcess() {
        if (!isWindows) return
        val dir = tmp.newFolder().toPath()
        val logFile = dir.resolve("cancel.log")
        val cancellation = BuildCancellation()
        val started = System.currentTimeMillis()
        val canceller = Thread {
            Thread.sleep(800)
            cancellation.cancel()
        }
        canceller.start()

        // ping 会睡约 29 秒；取消后应很快被杀掉
        val result = GradleBuildRunner().run(
            command = GradleCommand(
                dir,
                Path.of(System.getenv("ComSpec") ?: "cmd.exe"),
                listOf("/c", "ping", "-n", "30", "127.0.0.1"),
            ),
            logFile = logFile,
            redactor = Redactor(),
            cancellation = cancellation,
            listener = object : BuildOutputListener {},
        )
        canceller.join()
        val elapsed = System.currentTimeMillis() - started

        assertTrue("期望 Completed，实际: " + result, result is BuildRunResult.Completed)
        assertTrue("应标记为取消", (result as BuildRunResult.Completed).cancelled)
        assertTrue("取消应在 15 秒内生效，实际 " + elapsed + "ms", elapsed < 15_000)
    }

    @Test
    fun redactsSecretInLog() {
        val dir = tmp.newFolder().toPath()
        val logFile = dir.resolve("build-redact.log")
        val script = dir.resolve("echo.bat")
        if (!isWindows) return
        Files.writeString(script, "@echo off\r\necho token=vh-secret-value\r\n")
        GradleBuildRunner().run(
            command = GradleCommand(dir, script, emptyList()),
            logFile = logFile,
            redactor = Redactor().apply { register("vh-secret-value") },
            cancellation = BuildCancellation(),
            listener = object : BuildOutputListener {},
        )
        val log = Files.readString(logFile)
        assertTrue(log.contains("******"))
        assertFalse(log.contains("vh-secret-value"))
    }
}
