/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * 构建输出回调。行内容已脱敏。
 */
interface BuildOutputListener {
    fun onStarted(commandDescription: String) {}

    fun onLine(line: String) {}

    fun onFinished(exitCode: Int, cancelled: Boolean) {}
}
