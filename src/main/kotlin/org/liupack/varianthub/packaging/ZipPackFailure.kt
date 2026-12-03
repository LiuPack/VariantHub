/**
 * @author LiuPack
 */
package org.liupack.varianthub.packaging

/**
 * 打包失败原因。
 */
enum class ZipPackFailure {
    DUPLICATE_ENTRY,
    TARGET_EXISTS,
    MISSING_SOURCE,
    CANCELLED,
    IO_ERROR,
}
