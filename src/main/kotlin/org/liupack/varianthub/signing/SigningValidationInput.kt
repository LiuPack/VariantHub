/**
 * @author LiuPack
 */
package org.liupack.varianthub.signing

/**
 * 校验器输入：路径已解析为可用路径，口令为本次内存值。
 */
data class SigningValidationInput(
    val storeFile: String,
    val storeType: String,
    val keyAlias: String,
    val storePassword: String?,
    val keyPassword: String?,
)
