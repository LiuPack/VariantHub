package org.liupack.varianthub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 源码头部约定：文件以 package 开头，作者只出现在类注释里（package 之后），且每个文件恰好一处。
 *
 * @author LiuPack
 */
class SourceHeaderTest {

    private val sources: List<File> by lazy {
        val root = File("src")
        check(root.isDirectory) { "找不到源码目录: " + root.absolutePath }
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    @Test
    fun sourcesAreNotEmpty() {
        assertTrue("应扫描到 Kotlin 文件", sources.size > 100)
    }

    @Test
    fun everySourceStartsWithPackage() {
        val bad = sources.filter { file ->
            val first = file.readLines().firstOrNull { it.isNotBlank() }?.trim()
            first == null || !first.startsWith("package ")
        }
        assertTrue("这些文件的首个非空行不是 package：" + bad.map { it.path }, bad.isEmpty())
    }

    @Test
    fun everySourceHasExactlyOneAuthorInClassComment() {
        val bad = sources.mapNotNull { file ->
            val lines = file.readLines()
            // 只认 KDoc 里的 "@author xxx"，避免把断言字符串也算进来
            val kdocAuthor = Regex("""^\s*\*\s*@author\s+\S""")
            val authorLines = lines.withIndex().filter { kdocAuthor.containsMatchIn(it.value) }
            val packageIndex = lines.indexOfFirst { it.trim().startsWith("package ") }
            val wrongCount = authorLines.size != 1
            val mentionsLiuPack = authorLines.any { it.value.contains("@author LiuPack") }
            val belowPackage = authorLines.all { it.index > packageIndex }
            if (wrongCount || !mentionsLiuPack || !belowPackage) {
                file.path + " (author 行: " + authorLines.map { it.index + 1 } + ", package 行: " + (packageIndex + 1) + ")"
            } else {
                null
            }
        }
        assertEquals("作者注释应恰好一处且在 package 之后：" + bad, 0, bad.size)
    }
}
