package org.liupack.varianthub.model

/**
 * Gradle 任务状态（由 GradleOutputParser 解析得到）。
 *
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
enum class TaskState {
    SUCCESS,
    FAILED,
    UP_TO_DATE,
    SKIPPED,
    FROM_CACHE,
    CANCELLED,
}
