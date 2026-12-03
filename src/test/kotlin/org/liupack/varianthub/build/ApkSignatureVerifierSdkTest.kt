package org.liupack.varianthub.build

import org.junit.Assert.assertEquals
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
class ApkSignatureVerifierSdkTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun fakeSdk(name: String = "sdk"): File {
        val sdk = tmp.newFolder(name)
        File(sdk, "build-tools/37.0.0/lib").mkdirs()
        File(sdk, "build-tools/37.0.0/lib/apksigner.jar").writeText("jar")
        return sdk
    }

    @Test
    fun prefersIdeSdkPath() {
        val ide = fakeSdk("ide-sdk")
        val env = fakeSdk("env-sdk")
        val resolved = ApkSignatureVerifier.resolveSdkRoot(
            env = mapOf("ANDROID_HOME" to env.absolutePath),
            ideSdkPath = ide,
        )
        assertEquals(ide.absolutePath, resolved?.absolutePath)
    }

    @Test
    fun readsSdkDirFromLocalProperties() {
        val project = tmp.newFolder("project")
        val sdk = fakeSdk("local-sdk")
        File(project, "local.properties").writeText("sdk.dir=" + sdk.absolutePath.replace("\\", "\\\\") + "\n")
        val resolved = ApkSignatureVerifier.resolveSdkRoot(env = emptyMap(), projectBase = project)
        assertNotNull(resolved)
        assertEquals(sdk.absolutePath, resolved!!.absolutePath)
    }

    @Test
    fun fallsBackToAndroidHome() {
        val env = fakeSdk("env-sdk")
        val resolved = ApkSignatureVerifier.resolveSdkRoot(env = mapOf("ANDROID_HOME" to env.absolutePath))
        assertEquals(env.absolutePath, resolved?.absolutePath)
    }

    @Test
    fun derivesSdkFromAndroidSdkHome() {
        val home = tmp.newFolder("android-home")
        val sdk = File(home, "Sdk").apply { mkdirs() }
        File(sdk, "build-tools").mkdirs()
        val resolved = ApkSignatureVerifier.resolveSdkRoot(env = mapOf("ANDROID_SDK_HOME" to home.absolutePath))
        assertEquals(sdk.absolutePath, resolved?.absolutePath)
    }

    @Test
    fun ignoresDirectoryThatIsNotAnSdk() {
        val notSdk = tmp.newFolder("not-sdk")
        assertNull(ApkSignatureVerifier.resolveSdkRoot(env = mapOf("ANDROID_HOME" to notSdk.absolutePath)))
    }

    @Test
    fun reportsTriedPathsForDiagnostics() {
        val project = tmp.newFolder("project")
        val tried = ApkSignatureVerifier.triedPaths(
            env = mapOf("ANDROID_HOME" to "D:/env", "ANDROID_SDK_ROOT" to "D:/root"),
            projectBase = project,
        )
        assertTrue("应包含环境变量路径: " + tried, tried.any { it.contains("env") } && tried.any { it.contains("root") })
    }

    @Test
    fun localPropertiesMissingReturnsNull() {
        val project = tmp.newFolder("empty-project")
        assertNull(ApkSignatureVerifier.localPropertiesSdkDir(project))
    }
}
