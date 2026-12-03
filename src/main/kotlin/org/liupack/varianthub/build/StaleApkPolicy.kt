package org.liupack.varianthub.build

import org.liupack.varianthub.model.TaskState

/**
 * 旧产物策略：mtime 早于构建开始的 APK 只有在该任务 UP-TO-DATE / FROM-CACHE 时才可信
 * （Gradle 复用上次输出是正常现象）；否则视为可疑，不予打包。
 *
 * @author LiuPack
 */
object StaleApkPolicy {

    fun isAcceptable(stale: Boolean, taskState: TaskState?): Boolean =
        !stale || taskState == TaskState.UP_TO_DATE || taskState == TaskState.FROM_CACHE
}
