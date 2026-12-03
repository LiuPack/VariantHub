package org.liupack.varianthub.signing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * @author LiuPack
 */
class SigningProfileValidatorTest {

    private val keystore = File("src/test/resources/keystore/vh-test.jks")
    private val storePassword = "vh-test-pass"
    private val alias = "vh-test"

    private fun input(
        file: String = keystore.absolutePath,
        type: String = "AUTO",
        aliasName: String = alias,
        storePass: String? = storePassword,
        keyPass: String? = storePassword,
    ) = SigningValidationInput(
        storeFile = file,
        storeType = type,
        keyAlias = aliasName,
        storePassword = storePass,
        keyPassword = keyPass,
    )

    private fun failureOf(result: SigningCheck): SigningFailure {
        assertTrue("期望失败但得到: " + result, result is SigningCheck.Invalid)
        return (result as SigningCheck.Invalid).failure
    }

    @Test
    fun fixtureExists() {
        assertTrue("测试 keystore 缺失: " + keystore.absolutePath, keystore.isFile)
    }

    @Test
    fun validatesKeystoreWithAutoDetectedType() {
        val result = SigningProfileValidator.validate(input())
        assertTrue("期望校验通过但得到: " + result, result is SigningCheck.Valid)
        val valid = result as SigningCheck.Valid
        assertEquals("JKS", valid.storeType)
        assertTrue(valid.certificate.subject.contains("VariantHub"))
        assertTrue(valid.certificate.keyAlgorithm.contains("RSA"))
        assertFalse(valid.certificate.expiresSoon)
    }

    @Test
    fun validatesKeystoreWithExplicitType() {
        assertTrue(SigningProfileValidator.validate(input(type = "JKS")) is SigningCheck.Valid)
    }

    @Test
    fun reportsWrongStorePassword() {
        assertEquals(
            SigningFailure.WRONG_STORE_PASSWORD,
            failureOf(SigningProfileValidator.validate(input(storePass = "wrong-pass"))),
        )
    }

    @Test
    fun reportsMissingStorePassword() {
        assertEquals(
            SigningFailure.STORE_PASSWORD_MISSING,
            failureOf(SigningProfileValidator.validate(input(storePass = null))),
        )
    }

    @Test
    fun reportsMissingAlias() {
        assertEquals(
            SigningFailure.ALIAS_MISSING,
            failureOf(SigningProfileValidator.validate(input(aliasName = "no-such-alias"))),
        )
    }

    @Test
    fun reportsWrongKeyPassword() {
        assertEquals(
            SigningFailure.WRONG_KEY_PASSWORD,
            failureOf(SigningProfileValidator.validate(input(keyPass = "wrong-key-pass"))),
        )
    }

    @Test
    fun reportsMissingFile() {
        assertEquals(
            SigningFailure.STORE_FILE_MISSING,
            failureOf(SigningProfileValidator.validate(input(file = keystore.absolutePath + ".missing"))),
        )
    }

    @Test
    fun reportsBlankPath() {
        assertEquals(
            SigningFailure.STORE_FILE_MISSING,
            failureOf(SigningProfileValidator.validate(input(file = "   "))),
        )
    }

    @Test
    fun reportsUnsupportedStoreType() {
        assertEquals(
            SigningFailure.UNSUPPORTED_STORE_TYPE,
            failureOf(SigningProfileValidator.validate(input(type = "NOT-A-TYPE"))),
        )
    }

    /**
     * 实测：JDK 25 的 PKCS12 实现可以直接读 JKS（双格式兼容），
     * 因此"显式 PKCS12 + .jks 文件"仍然校验通过——这里显式锁住该行为，避免后续误判。
     */
    @Test
    fun pkcs12CanReadJksOnThisJdk() {
        assertTrue(SigningProfileValidator.validate(input(type = "PKCS12")) is SigningCheck.Valid)
    }
}
