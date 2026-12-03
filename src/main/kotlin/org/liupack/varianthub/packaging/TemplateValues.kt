package org.liupack.varianthub.packaging

import org.liupack.varianthub.model.ReleaseVariant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * 由选择结果构造模板变量值，UI 预览与校验器共用同一套规则。
 *
 * @author LiuPack
 */
object TemplateValues {

    private val DATE = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val TIME = DateTimeFormatter.ofPattern("HHmm")
    private val DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun zip(projectName: String, selected: List<ReleaseVariant>, now: ZonedDateTime): Map<String, String> = mapOf(
        "projectName" to projectName.ifBlank { "project" },
        "version" to commonVersion(selected),
        "buildType" to (selected.firstOrNull()?.buildType ?: "release"),
        "yyyyMMdd" to now.format(DATE),
        "HHmm" to now.format(TIME),
        "yyyyMMdd-HHmmss" to now.format(DATE_TIME),
        "count" to selected.size.toString(),
    )

    fun entry(variant: ReleaseVariant, index: Int): Map<String, String> = mapOf(
        "app" to variant.app,
        "modulePath" to ":${variant.app}",
        "variant" to variant.name,
        "flavors" to variant.flavors.joinToString("-"),
        "buildType" to variant.buildType,
        "versionName" to variant.versionName.ifBlank { "unknown" },
        "versionCode" to (variant.versionCode?.toString() ?: "0"),
        "applicationId" to variant.applicationId.ifBlank { "unknown" },
        "index" to index.toString(),
    )

    /** 全部 APK 版本一致时取该值，否则 `multi`。 */
    fun commonVersion(selected: List<ReleaseVariant>): String {
        val versions = selected.map { it.versionName }.filter { it.isNotBlank() }.distinct()
        return when {
            versions.size == 1 -> versions.single()
            versions.isEmpty() -> "unknown"
            else -> "multi"
        }
    }
}
