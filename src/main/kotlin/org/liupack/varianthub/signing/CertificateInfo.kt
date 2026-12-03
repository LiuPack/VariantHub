package org.liupack.varianthub.signing

import java.time.Instant

/**
 * 证书摘要，用于"测试签名"结果展示。
 *
 * @author LiuPack
 */
data class CertificateInfo(
    val subject: String,
    val issuer: String,
    val keyAlgorithm: String,
    val signatureAlgorithm: String,
    val notAfter: Instant?,
    val daysUntilExpiry: Long?,
) {
    val expiresSoon: Boolean get() = daysUntilExpiry != null && daysUntilExpiry in 0..WARN_DAYS

    private companion object {
        const val WARN_DAYS = 30L
    }
}
