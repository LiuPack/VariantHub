package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * @author LiuPack
 */
class ApkSignatureVerifierTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun parsesVerifiedOutput() {
        val output = """
            Verification successful
            V2 Signer: certificate DN: CN=VariantHub Test, OU=QA, O=VariantHub, L=Shanghai, C=CN
            V2 Signer: certificate SHA-256 digest: abc
        """.trimIndent()
        val result = ApkSignatureVerifier.parse(output, 0)
        assertTrue(result.valid)
        assertEquals("CN=VariantHub Test, OU=QA, O=VariantHub, L=Shanghai, C=CN", result.certificateDn)
    }

    @Test
    fun rejectsFailedVerification() {
        val result = ApkSignatureVerifier.parse("DOES NOT VERIFY\nERROR: Missing META-INF/", 1)
        assertFalse(result.valid)
        assertNull(result.certificateDn)
    }

    @Test
    fun resolvesSdkRootFromEnvironment() {
        // 必须是"看起来像 SDK"的目录（含 build-tools 或 platform-tools），否则会被跳过
        val dir = tmp.newFolder("sdk").apply { java.io.File(this, "build-tools").mkdirs() }
        val root = ApkSignatureVerifier.resolveSdkRoot(mapOf("ANDROID_SDK_ROOT" to dir.absolutePath))
        assertNotNull(root)
        assertEquals(dir.absolutePath, root!!.absolutePath)
    }

    @Test
    fun ignoresMissingEnvironment() {
        assertNull(ApkSignatureVerifier.resolveSdkRoot(emptyMap()))
    }

    @Test
    fun findsNewestApksignerJar() {
        val sdk = tmp.newFolder("sdk")
        for (version in listOf("34.0.0", "37.0.0")) {
            File(sdk, "build-tools/$version/lib").mkdirs()
            File(sdk, "build-tools/$version/lib/apksigner.jar").writeText("jar")
        }
        val found = ApkSignatureVerifier.findApksignerJar(sdk)
        assertNotNull(found)
        assertTrue("应选最高版本，实际: $found", found!!.toString().contains("37.0.0"))
    }

    @Test
    fun returnsNullWithoutBuildTools() {
        val sdk = tmp.newFolder("empty-sdk")
        assertNull(ApkSignatureVerifier.findApksignerJar(sdk))
        assertNull(ApkSignatureVerifier.findApksignerJar(null))
    }

    @Test
    fun javaExecutableExists() {
        assertTrue(ApkSignatureVerifier.javaExecutable().toFile().exists())
    }
}
