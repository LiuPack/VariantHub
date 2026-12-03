/**
 * @author LiuPack
 */
package org.liupack.varianthub.discovery

/**
 * 从 IDE 模型读出的 signingConfig 快照。**不含口令**。
 */
data class RawSigningConfig(
    val name: String,
    val storeFile: String?,
    val keyAlias: String?,
)
