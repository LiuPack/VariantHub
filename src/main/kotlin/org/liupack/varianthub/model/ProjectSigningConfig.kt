/**
 * @author LiuPack
 */
package org.liupack.varianthub.model

/**
 * 工程 build.gradle 里已有的 signingConfig 摘要（**不含口令**）。
 */
data class ProjectSigningConfig(
    val name: String,
    val storeFile: String,
    val keyAlias: String,
)
