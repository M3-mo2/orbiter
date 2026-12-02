package com.orbiter.core.media.gl

import com.orbiter.core.model.BlendMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlendModeGlslTest {

    @Test
    fun toGlIdIsABijectionOverAllModes() {
        val ids = BlendMode.entries.map { it.toGlId() }

        assertEquals(25, BlendMode.entries.size)
        assertEquals(ids.size, ids.toSet().size)
        assertEquals((0 until ids.size).toSet(), ids.toSet())
    }

    @Test
    fun everyModeNameAppearsExactlyOnceInTheShader() {
        for (mode in BlendMode.entries) {
            val name = mode.name
            val first = BLEND_FRAGMENT_SHADER_SOURCE.indexOf(name)
            assertTrue("$name is missing from the blend shader", first >= 0)
            assertEquals(
                "$name appears more than once (a formula was probably reused)",
                first,
                BLEND_FRAGMENT_SHADER_SOURCE.lastIndexOf(name),
            )
        }
    }
}
