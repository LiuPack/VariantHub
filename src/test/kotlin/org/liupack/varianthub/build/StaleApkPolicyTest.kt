package org.liupack.varianthub.build

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.liupack.varianthub.model.TaskState

/**
 * @author LiuPack
 */
class StaleApkPolicyTest {

    @Test
    fun freshOutputAlwaysAcceptable() {
        assertTrue(StaleApkPolicy.isAcceptable(stale = false, taskState = TaskState.SUCCESS))
        assertTrue(StaleApkPolicy.isAcceptable(stale = false, taskState = null))
    }

    @Test
    fun staleOutputAcceptedOnlyWhenTaskReused() {
        assertTrue(StaleApkPolicy.isAcceptable(stale = true, taskState = TaskState.UP_TO_DATE))
        assertTrue(StaleApkPolicy.isAcceptable(stale = true, taskState = TaskState.FROM_CACHE))
    }

    @Test
    fun staleOutputRejectedWhenTaskActuallyRan() {
        assertFalse(StaleApkPolicy.isAcceptable(stale = true, taskState = TaskState.SUCCESS))
        assertFalse(StaleApkPolicy.isAcceptable(stale = true, taskState = TaskState.FAILED))
        assertFalse(StaleApkPolicy.isAcceptable(stale = true, taskState = null))
    }
}
