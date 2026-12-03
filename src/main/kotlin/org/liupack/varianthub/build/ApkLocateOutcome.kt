/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * APK 定位结果。
 */
sealed interface ApkLocateOutcome {
    data class Found(val apks: List<LocatedApk>) : ApkLocateOutcome

    data class Missing(val failure: ApkLocateFailure, val detail: String) : ApkLocateOutcome
}
