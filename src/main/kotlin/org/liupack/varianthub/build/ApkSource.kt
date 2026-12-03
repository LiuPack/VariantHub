/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * APK 的定位来源。
 */
enum class ApkSource {
    /** 来自 AGP 的 output-metadata.json（权威）。 */
    METADATA,

    /** 兜底扫描 outputs/apk 目录。 */
    SCAN,
}
