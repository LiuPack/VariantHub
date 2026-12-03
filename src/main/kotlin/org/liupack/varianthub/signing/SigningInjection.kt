/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * 一个模块的签名注入配置。**刻意不含任何口令字段** —— 口令只经 secrets 文件传输。
 */
data class SigningInjection(
    val modulePath: String,
    val storeFile: String,
    val keyAlias: String,
    val v1: Boolean,
    val v2: Boolean,
    val overrideFlavors: Boolean,
    val storeType: String? = null,
) {
    val secretKey: String get() = SecretKeys.secretKey(modulePath)
}
