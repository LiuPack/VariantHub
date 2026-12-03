package org.liupack.varianthub.build

import com.intellij.openapi.project.Project
import java.util.concurrent.ConcurrentHashMap

/**
 * 项目级构建锁注册表：同一工程同一时刻只允许一次批量构建。
 *
 * @author LiuPack
 */
object BuildLockRegistry {

    private val locks = ConcurrentHashMap<String, BuildLock>()

    fun lockForProject(project: Project): BuildLock = lockFor(project.locationHash)

    fun lockFor(key: String): BuildLock = locks.computeIfAbsent(key) { BuildLock() }
}
