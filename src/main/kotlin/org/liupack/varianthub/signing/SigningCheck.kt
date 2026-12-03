package org.liupack.varianthub.signing

/**
 * 签名校验结果。
 *
 * @author LiuPack
 */
sealed interface SigningCheck {
    data class Valid(
        val storeType: String,
        val certificate: CertificateInfo,
    ) : SigningCheck

    data class Invalid(
        val failure: SigningFailure,
        val detail: String,
    ) : SigningCheck
}
