package org.liupack.varianthub

import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * 守卫：主源码里不允许出现中文字面量（注释除外）。
 *
 * 所有用户可见文案必须走 `VariantHubBundle.message(...)`，否则英文环境下无法切换。
 *
 * @author LiuPack
 */
class NoHardcodedCjkTest {

    private val sourceRoot = Path.of("src", "main", "kotlin")

    @Test
    fun mainSourcesHaveNoHardcodedCjkStrings() {
        assertTrue("缺少源码目录: $sourceRoot", Files.isDirectory(sourceRoot))
        val offenders = mutableListOf<String>()
        Files.walk(sourceRoot).use { stream ->
            stream.filter { it.toString().endsWith(".kt") }.forEach { file ->
                val code = stripComments(Files.readString(file))
                code.lineSequence().forEachIndexed { index, line ->
                    if (line.any { it.isCjk() }) {
                        offenders += file.fileName.toString() + ":" + (index + 1) + " " + line.trim().take(80)
                    }
                }
            }
        }
        assertTrue("发现硬编码中日韩文案（应改用 bundle）: $offenders", offenders.isEmpty())
    }

    private fun stripComments(source: String): String =
        source.replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
            .lineSequence()
            .joinToString("\n") { line -> line.substringBefore("//") }

    private fun Char.isCjk(): Boolean =
        this in '\u4e00'..'\u9fff' || this in '\u3040'..'\u30ff' || this in '\uac00'..'\ud7af'
}
