package org.liupack.varianthub.packaging

import org.liupack.varianthub.model.ApkArtifact
import org.liupack.varianthub.model.ReleaseVariant

/**
 * 把计划好的 zip 条目名分配到实际产物。
 *
 * 键必须是 **app + 变体名**：不同 app 常有同名变体（例如都叫 `freeRelease`），
 * 只按变体名建映射会让后一个覆盖前一个，打包出来的条目名与 APK 内容错配。
 *
 * @author LiuPack
 */
object EntryNamePlanner {

    fun plan(
        selected: List<ReleaseVariant>,
        plannedNames: List<String>,
        artifacts: List<ApkArtifact>,
    ): Map<ApkArtifact, String> {
        val plannedByKey = HashMap<String, String>(selected.size * 2)
        selected.forEachIndexed { index, variant ->
            plannedByKey[key(variant.app, variant.name)] = plannedNames.getOrElse(index) { variant.name + ".apk" }
        }

        val allocator = UniqueNameAllocator()
        val result = LinkedHashMap<ApkArtifact, String>(artifacts.size * 2)
        artifacts.forEach { artifact ->
            val desired = plannedByKey[key(artifact.app, artifact.variant)] ?: (artifact.variant + ".apk")
            result[artifact] = allocator.allocate(desired)
        }
        return result
    }

    private fun key(app: String, variant: String): String = app + "\u0000" + variant
}
