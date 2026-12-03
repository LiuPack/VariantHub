package org.liupack.varianthub.packaging

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * @author LiuPack
 */
class UniqueNameAllocatorTest {

    @Test
    fun keepsFirstOccurrence() {
        val allocator = UniqueNameAllocator()
        assertEquals("a.apk", allocator.allocate("a.apk"))
    }

    @Test
    fun appendsSuffixBeforeExtension() {
        val allocator = UniqueNameAllocator()
        assertEquals("a.apk", allocator.allocate("a.apk"))
        assertEquals("a-2.apk", allocator.allocate("a.apk"))
        assertEquals("a-3.apk", allocator.allocate("a.apk"))
    }

    @Test
    fun comparesCaseInsensitively() {
        val allocator = UniqueNameAllocator()
        assertEquals("App.APK", allocator.allocate("App.APK"))
        // 保留后到名称自身的大小写，只保证"不重名"
        assertEquals("app-2.apk", allocator.allocate("app.apk"))
    }

    @Test
    fun handlesNamesWithoutExtension() {
        val allocator = UniqueNameAllocator()
        assertEquals("mapping", allocator.allocate("mapping"))
        assertEquals("mapping-2", allocator.allocate("mapping"))
    }

    @Test
    fun resetClearsHistory() {
        val allocator = UniqueNameAllocator()
        allocator.allocate("a.apk")
        allocator.reset()
        assertEquals("a.apk", allocator.allocate("a.apk"))
    }
}
