/**
 * @author LiuPack
 */
package org.liupack.varianthub.discovery

/**
 * 读取已同步 Android 模型的最小契约。
 *
 * 生产实现是 [SyncedAndroidModelReader]（唯一接触 com.android.tools.idea.* 的类），
 * 单测用内存实现替换。
 */
interface AndroidModelReader {
    fun read(): List<RawModule>
}
