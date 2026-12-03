/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * APK 定位失败原因。
 */
enum class ApkLocateFailure {
    NO_OUTPUT_DIR,
    NO_APK_FOUND,
    ONLY_UNSIGNED,
    MALFORMED_METADATA,
}
