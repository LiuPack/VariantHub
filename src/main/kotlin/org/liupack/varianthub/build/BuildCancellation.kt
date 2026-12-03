package org.liupack.varianthub.build

import java.util.concurrent.atomic.AtomicBoolean

/**
 * 构建取消信号：UI 的 Stop 按钮置位，runner 轮询后杀进程树。
 *
 * @author LiuPack
 */
class BuildCancellation {

    private val cancelled = AtomicBoolean(false)

    val isCancelled: Boolean get() = cancelled.get()

    fun cancel() {
        cancelled.set(true)
    }
}
