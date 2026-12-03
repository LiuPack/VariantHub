package org.liupack.varianthub.build

import org.liupack.varianthub.util.Redactor
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * 启动 Gradle 进程、流式转发输出、写日志、支持取消。
 *
 * 取消语义：destroy 进程树并等待；Gradle 客户端断开后 daemon 会自行取消当前构建。
 *
 * @author LiuPack
 */
class GradleBuildRunner {

    fun run(
        command: GradleCommand,
        logFile: Path,
        redactor: Redactor,
        cancellation: BuildCancellation,
        listener: BuildOutputListener,
    ): BuildRunResult {
        logFile.parent?.let { Files.createDirectories(it) }
        val process = try {
            ProcessBuilder(listOf(command.executable.toString()) + command.arguments)
                .directory(command.workingDirectory.toFile())
                .apply { environment().putAll(command.environment) }
                .start()
        } catch (error: Exception) {
            return BuildRunResult.FailedToStart(error.message ?: error.javaClass.simpleName)
        }

        val writer = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8)
        val writeLock = Any()
        val sink: (String) -> Unit = { line ->
            listener.onLine(line)
            synchronized(writeLock) {
                writer.write(line)
                writer.newLine()
                writer.flush()
            }
        }

        listener.onStarted(command.describe())

        val watcher = Thread {
            while (process.isAlive) {
                if (cancellation.isCancelled) {
                    terminate(process)
                    return@Thread
                }
                try {
                    Thread.sleep(POLL_INTERVAL_MS)
                } catch (interrupted: InterruptedException) {
                    return@Thread
                }
            }
        }.apply {
            isDaemon = true
            name = "VariantHub-cancel-watcher"
            start()
        }

        try {
            BuildOutputPump.pump(listOf(process.inputStream, process.errorStream), redactor, LineDecoder(), sink)
            val exitCode = process.waitFor()
            val cancelled = cancellation.isCancelled
            listener.onFinished(exitCode, cancelled)
            return BuildRunResult.Completed(exitCode = exitCode, cancelled = cancelled, logFile = logFile)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            terminate(process)
            return BuildRunResult.Completed(exitCode = -1, cancelled = true, logFile = logFile)
        } finally {
            watcher.interrupt()
            runCatching {
                synchronized(writeLock) { writer.flush() }
            }
            runCatching { writer.close() }
        }
    }

    private fun terminate(process: Process) {
        runCatching { process.descendants().forEach { it.destroy() } }
        runCatching { process.destroy() }
        runCatching {
            if (!process.waitFor(TERMINATE_GRACE_MS, TimeUnit.MILLISECONDS)) {
                process.descendants().forEach { it.destroyForcibly() }
                process.destroyForcibly()
                process.waitFor(TERMINATE_GRACE_MS, TimeUnit.MILLISECONDS)
            }
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 200L
        const val TERMINATE_GRACE_MS = 5000L
    }
}
