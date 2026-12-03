/**
 * @author LiuPack
 */
package org.liupack.varianthub.discovery

/**
 * 从 IDE 模型读出的变体快照，不含任何平台类型，便于单测。
 */
data class RawVariant(
    val name: String,
    val buildType: String,
    val productFlavors: List<String>,
    val displayName: String,
    val assembleTaskName: String?,
    val applicationId: String,
    val versionName: String,
    val versionCode: Int?,
    val signedByProject: Boolean,
)
