package com.payangar.softleaves.client.foliage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.payangar.softleaves.GameBootstrap;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FoliageShadeTest {
    private static final int LIGHT = 200 << 16 | 100;

    @BeforeAll
    static void bootstrap() {
        GameBootstrap.run();
    }

    @Test
    void aBodyIsCoveredByThePartOfItInLeaves() {
        FoliageSearch foliage = LeavesLevel.search(pos -> pos.getX() >= 0);
        assertEquals(0.25F, FoliageShade.coverOf(foliage, new AABB(-0.75, 0.0, 0.0, 0.25, 2.0, 1.0)), 1.0E-6F);
    }

    /** A map may summon an entity of any size, read each frame. */
    @Test
    void aGiantBodyIsNotLookedInto() {
        FoliageSearch foliage = LeavesLevel.search(pos -> {
            throw new AssertionError("reads " + pos);
        });
        assertEquals(0.0F, FoliageShade.coverOf(foliage, new AABB(0.0, 0.0, 0.0, 100.0, 0.1, 100.0)));
    }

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
