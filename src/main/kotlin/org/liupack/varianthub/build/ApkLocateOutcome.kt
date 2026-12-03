package org.liupack.varianthub.build

/**
 * APK 定位结果。
 *
 * @author LiuPack
 */
sealed interface ApkLocateOutcome {
    data class Found(val apks: List<LocatedApk>) : ApkLocateOutcome

    data class Missing(val failure: ApkLocateFailure, val detail: String) : ApkLocateOutcome
}
