package org.liupack.varianthub.build

import org.liupack.varianthub.model.TaskState

/**
 * 输出解析快照。
 *
 * @author LiuPack
 */
data class ParseResult(
    val taskStates: Map<String, TaskState>,
    val result: BuildResultKind,
) {
    val hasFailures: Boolean
        get() = taskStates.values.any { it == TaskState.FAILED } || result == BuildResultKind.FAILED

    val failedTasks: List<String>
        get() = taskStates.filterValues { it == TaskState.FAILED }.keys.toList()

    val successfulTaskCount: Int
        get() = taskStates.values.count { it == TaskState.SUCCESS }
}
