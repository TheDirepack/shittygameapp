package com.thedirepack.shittygameapp.modes.arrowescape

import org.junit.Assert.assertEquals
import org.junit.Test

class ArrowEscapeBoundaryTest {
    @Test fun `maximum level index retains capped arrow target`() {
        val config = ArrowEscapeLevelConfig.forLevel(Int.MAX_VALUE)
        assertEquals(config.width * config.height / 2, config.targetArrows)
        ArrowEscapeGenerator().generate(0L, Int.MAX_VALUE)
    }
}
