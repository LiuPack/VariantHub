package org.liupack.varianthub.signing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * @author LiuPack
 */
class InMemorySecretStoreTest {

    private val store = InMemorySecretStore()

    @Test
    fun savesAndLoadsSecret() {
        store.save("p1", StoredSecret("store-pass", "key-pass"))
        val loaded = store.load("p1")
        assertNotNull(loaded)
        assertEquals("store-pass", loaded!!.storePassword)
        assertEquals("key-pass", loaded.keyPassword)
    }

    @Test
    fun overwritesExistingSecret() {
        store.save("p1", StoredSecret("a", "b"))
        store.save("p1", StoredSecret("c", "d"))
        assertEquals("c", store.load("p1")!!.storePassword)
    }

    @Test
    fun emptySecretRemovesEntry() {
        store.save("p1", StoredSecret("a", "b"))
        store.save("p1", StoredSecret(null, null))
        assertNull(store.load("p1"))
    }

    @Test
    fun clearRemovesEntry() {
        store.save("p1", StoredSecret("a", "b"))
        store.clear("p1")
        assertNull(store.load("p1"))
    }

    @Test
    fun missingProfileReturnsNull() {
        assertNull(store.load("unknown"))
    }
}
