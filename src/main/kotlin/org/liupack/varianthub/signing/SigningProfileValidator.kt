package org.liupack.varianthub.signing

import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * keystore 校验：文件可用 → 类型（AUTO 时探测）→ storePassword → alias → keyPassword → 证书有效期。
 *
 * 纯 JDK 实现，不依赖 IDE，可单测。返回结构化失败原因，界面按 [SigningFailure] 本地化文案。
 *
 * @author LiuPack
 */
object SigningProfileValidator {

    private const val TYPE_JKS = "JKS"
    private const val TYPE_PKCS12 = "PKCS12"
    private const val AUTO = "AUTO"
    private val KNOWN_TYPES = listOf(TYPE_JKS, TYPE_PKCS12)

    fun validate(input: SigningValidationInput): SigningCheck {
        val path = input.storeFile.trim()
        if (path.isEmpty()) return invalid(SigningFailure.STORE_FILE_MISSING, "keystore path is empty")
        val file = File(path)
        if (!file.exists()) return invalid(SigningFailure.STORE_FILE_MISSING, file.absolutePath)
        if (!file.isFile) return invalid(SigningFailure.NOT_A_FILE, file.absolutePath)
        if (!file.canRead()) return invalid(SigningFailure.UNREADABLE, file.absolutePath)

        val alias = input.keyAlias.trim()
        if (alias.isEmpty()) return invalid(SigningFailure.ALIAS_MISSING, "alias is empty")

        val storePassword = input.storePassword
        if (storePassword.isNullOrEmpty()) {
            return invalid(SigningFailure.STORE_PASSWORD_MISSING, file.name)
        }
        val keyPassword = input.keyPassword?.takeIf { it.isNotEmpty() } ?: storePassword

        val types = candidateTypes(input.storeType, file)
        var fallback: SigningCheck.Invalid? = null
        for (type in types) {
            when (val result = load(file, type, alias, storePassword, keyPassword)) {
                is SigningCheck.Valid -> return result
                is SigningCheck.Invalid -> {
                    val retryable = type !in types.last() &&
                        (result.failure == SigningFailure.WRONG_STORE_PASSWORD ||
                            result.failure == SigningFailure.UNSUPPORTED_STORE_TYPE)
                    if (retryable) {
                        fallback = result
                    } else {
                        return result
                    }
                }
            }
        }
        return fallback ?: invalid(SigningFailure.UNKNOWN, file.name)
    }

    private fun candidateTypes(declared: String, file: File): List<String> {
        val normalized = declared.trim().uppercase()
        if (normalized.isNotEmpty() && normalized != AUTO) return listOf(normalized)
        val name = file.name.lowercase()
        return when {
            name.endsWith(".p12") || name.endsWith(".pfx") -> listOf(TYPE_PKCS12, TYPE_JKS)
            name.endsWith(".jks") || name.endsWith(".keystore") -> KNOWN_TYPES
            else -> KNOWN_TYPES
        }
    }

    private fun load(
        file: File,
        type: String,
        alias: String,
        storePassword: String,
        keyPassword: String,
    ): SigningCheck {
        val store = try {
            KeyStore.getInstance(type)
        } catch (error: Exception) {
            return invalid(SigningFailure.UNSUPPORTED_STORE_TYPE, "$type: ${error.message ?: error.javaClass.simpleName}")
        }

        try {
            file.inputStream().use { stream -> store.load(stream, storePassword.toCharArray()) }
        } catch (error: Exception) {
            return invalid(SigningFailure.WRONG_STORE_PASSWORD, error.message ?: error.javaClass.simpleName)
        }

        if (!store.containsAlias(alias)) return invalid(SigningFailure.ALIAS_MISSING, alias)

        try {
            store.getKey(alias, keyPassword.toCharArray())
        } catch (error: Exception) {
            return invalid(SigningFailure.WRONG_KEY_PASSWORD, error.javaClass.simpleName)
        }

        val certificate = store.getCertificate(alias) as? X509Certificate
            ?: return invalid(SigningFailure.NOT_A_CERTIFICATE, alias)
        val notAfter = certificate.notAfter?.toInstant()
        if (notAfter != null && Instant.now().isAfter(notAfter)) {
            return invalid(SigningFailure.EXPIRED_CERTIFICATE, notAfter.toString())
        }
        val days = notAfter?.let { ChronoUnit.DAYS.between(Instant.now(), it) }
        return SigningCheck.Valid(
            storeType = type,
            certificate = CertificateInfo(
                subject = certificate.subjectX500Principal.name,
                issuer = certificate.issuerX500Principal.name,
                keyAlgorithm = certificate.publicKey.algorithm,
                signatureAlgorithm = certificate.sigAlgName,
                notAfter = notAfter,
                daysUntilExpiry = days,
            ),
        )
    }

    private fun invalid(failure: SigningFailure, detail: String): SigningCheck.Invalid =
        SigningCheck.Invalid(failure, detail)
}
