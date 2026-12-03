package org.liupack.varianthub.build

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class BuildLockTest {

    @Test
    fun acquiresOnlyOnce() {
        val lock = BuildLock()
        assertTrue(lock.tryAcquire())
        assertFalse(lock.tryAcquire())
        assertTrue(lock.isHeld)
    }

    @Test
    fun releaseAllowsReacquire() {
        val lock = BuildLock()
        lock.tryAcquire()
        lock.release()
        assertFalse(lock.isHeld)
        assertTrue(lock.tryAcquire())
    }

    @Test
    fun releaseIsIdempotent() {
        val lock = BuildLock()
        lock.release()
        lock.release()
        assertTrue(lock.tryAcquire())
    }
}
