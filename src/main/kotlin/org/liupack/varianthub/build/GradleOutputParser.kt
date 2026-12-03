package org.liupack.varianthub.build

import org.liupack.varianthub.model.TaskState

/**
 * 解析 Gradle `--console=plain` 输出中的任务状态与总体结果。
 *
 * 只作为辅助事实：APK 是否存在以 ApkLocator 为准。
 *
 * @author LiuPack
 */
class GradleOutputParser {

    private val taskStates = LinkedHashMap<String, TaskState>()
    private var result = BuildResultKind.UNKNOWN

    fun consume(line: String) {
        val trimmed = line.trimEnd('\r', '\n', ' ')
        if (trimmed.isEmpty()) return

        if (trimmed.startsWith(BUILD_SUCCESSFUL)) {
            result = BuildResultKind.SUCCESS
            return
        }
        if (trimmed.startsWith(BUILD_FAILED)) {
            result = BuildResultKind.FAILED
            return
        }

        val match = TASK_LINE.matchEntire(trimmed) ?: return
        record(match.groupValues[1], match.groupValues[2])
    }

    fun consumeAll(lines: Iterable<String>) = lines.forEach { consume(it) }

    fun snapshot(): ParseResult = ParseResult(taskStates.toMap(), result)

    private fun record(task: String, status: String) {
        val state = when (status) {
            "" -> TaskState.SUCCESS
            "FAILED" -> TaskState.FAILED
            "UP-TO-DATE" -> TaskState.UP_TO_DATE
            "SKIPPED" -> TaskState.SKIPPED
            "NO-SOURCE" -> TaskState.SKIPPED
            "FROM-CACHE" -> TaskState.FROM_CACHE
            else -> return
        }
        val previous = taskStates[task]
        // FAILED 优先于先前的乐观 SUCCESS
        if (previous == TaskState.FAILED && state != TaskState.FAILED) return
        taskStates[task] = state
    }

    private companion object {
        val TASK_LINE = Regex("^> Task (\\S+)(?: (\\S+))?$")
        const val BUILD_SUCCESSFUL = "BUILD SUCCESSFUL"
        const val BUILD_FAILED = "BUILD FAILED"
    }
}
