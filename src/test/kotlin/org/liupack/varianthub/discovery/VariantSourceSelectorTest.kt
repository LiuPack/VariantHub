package org.liupack.varianthub.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * @author LiuPack
 */
class VariantSourceSelectorTest {

    @Test
    fun prefersCoreVariantsWhenBothPresent() {
        val picked = VariantSourceSelector.select(ideVariants = listOf("selected"), coreVariants = listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c"), picked)
    }

    @Test
    fun fallsBackToIdeVariantsWhenCoreIsEmpty() {
        val picked = VariantSourceSelector.select(ideVariants = listOf("only"), coreVariants = emptyList<String>())
        assertEquals(listOf("only"), picked)
    }

    @Test
    fun returnsEmptyWhenBothEmpty() {
        assertTrue(VariantSourceSelector.select(emptyList<String>(), emptyList()).isEmpty())
    }
}
