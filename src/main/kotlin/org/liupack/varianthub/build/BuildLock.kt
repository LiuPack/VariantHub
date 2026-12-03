package org.liupack.varianthub.build

import java.util.concurrent.atomic.AtomicBoolean

/**
 * 项目级单实例锁：同一工程同一时刻只允许一次批量构建。
 *
 * @author LiuPack
 */
class BuildLock {

    private val held = AtomicBoolean(false)

    val isHeld: Boolean get() = held.get()

    /** 获取锁；已被占用时返回 false。 */
    fun tryAcquire(): Boolean = held.compareAndSet(false, true)

    /** 释放锁；重复调用无害。 */
    fun release() {
        held.set(false)
    }
}
