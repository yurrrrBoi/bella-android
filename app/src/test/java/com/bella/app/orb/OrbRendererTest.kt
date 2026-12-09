package com.bella.app.orb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbRendererTest {

    @Test
    fun frameHasExpectedSize() {
        val renderer = OrbRenderer(48, 9f, 2)
        assertEquals(48 * 48, renderer.render(0.4f, 0f, 0f, 0f, null, 1f).size)
    }

    @Test
    fun coreIsVisibleAndCornersAreTransparent() {
        val renderer = OrbRenderer(48, 9f, 2)
        val pixels = renderer.render(0.4f, 0f, 0f, 0f, null, 1f)
        val centerAlpha = (pixels[24 * 48 + 24] ushr 24) and 0xFF
        val cornerAlpha = (pixels[0] ushr 24) and 0xFF
        assertTrue(centerAlpha > 0)
        assertEquals(0, cornerAlpha)
    }

    @Test
    fun listeningChangesTheFrame() {
        val renderer = OrbRenderer(48, 9f, 2)
        val standby = renderer.render(0.4f, 0f, 0f, 0f, null, 1f)
        val listening = renderer.render(0.4f, 1f, 0f, 0f, null, 1f)
        assertNotEquals(standby[24 * 48 + 24], listening[24 * 48 + 24])
    }
}
