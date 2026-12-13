package com.aion.calculator.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class EngineInfoTest {
    @Test
    fun `engine reports its identity`() {
        assertEquals("aion-engine", engineName())
        assertEquals(1, engineVersion())
    }
}
