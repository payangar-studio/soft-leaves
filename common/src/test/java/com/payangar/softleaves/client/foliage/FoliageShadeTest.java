package com.payangar.softleaves.client.foliage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FoliageShadeTest {
    private static final int LIGHT = 200 << 16 | 100;

    @Test
    void theSkyAndTheBlocksAreDimmedWithDepth() {
        assertEquals(136 << 16 | 68, FoliageShade.shade(LIGHT, 1.0F, 0.0F));
        assertEquals(90 << 16 | 45, FoliageShade.shade(LIGHT, 1.0F, 3.0F));
    }

    @Test
    void aBodyHalfOutIsHalfAsShaded() {
        assertEquals(168 << 16 | 84, FoliageShade.shade(LIGHT, 0.5F, 0.0F));
    }
}
