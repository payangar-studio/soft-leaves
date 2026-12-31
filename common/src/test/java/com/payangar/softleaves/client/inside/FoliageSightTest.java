package com.payangar.softleaves.client.inside;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.GameBootstrap;
import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.foliage.LeavesLevel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The camera looks along x at a body 6 blocks away. */
class FoliageSightTest {
    private static final Vec3 EYES = new Vec3(0.5, 0.5, 0.5);
    private static final Vec3 AHEAD = new Vec3(6.0, 0.0, 0.0);

    @BeforeAll
    static void bootstrap() {
        GameBootstrap.run();
    }

    private final FoliageSight sight = new FoliageSight();

    @Test
    void leavesThatTouchOpenTogether() {
        // One long foliage, close to the camera by one end.
        look(LeavesLevel.search(pos -> isAt(pos, 1, 5)), EYES, 1.0F);
        assertEquals(1.0F, opening(1), 0.01F);
        assertEquals(opening(1), opening(5));
    }

    @Test
    void theSecondFoliageOnTheLineOfSightStaysClosed() {
        FoliageSearch foliage = LeavesLevel.search(pos -> isAt(pos, 1, 1) || isAt(pos, 3, 4));
        look(foliage, EYES, 1.0F);
        assertEquals(1.0F, opening(1), 0.01F);
        assertEquals(0.0F, opening(3));
        LongSet leaves = new LongOpenHashSet();
        sight.collect(EYES, EYES.add(AHEAD), false, 0.0, leaves);
        assertTrue(leaves.contains(BlockPos.asLong(1, 0, 0)));
    }

    @Test
    void oneLeftBehindClosesAsTheNextOneOpens() {
        FoliageSearch foliage = LeavesLevel.search(pos -> isAt(pos, 1, 1) || isAt(pos, 3, 4));
        look(foliage, EYES, 1.0F);
        // Halfway out of the first one: its middle is behind the camera.
        look(foliage, EYES.add(1.2, 0.0, 0.0), 1.0F);
        assertTrue(opening(3) > 0.5F, "the next one opens by " + opening(3));
        look(foliage, EYES.add(5.0, 0.0, 0.0), 1.0F);
        assertEquals(0.0F, opening(1));
    }

    @Test
    void foliageFarFromTheCameraIsClosed() {
        look(LeavesLevel.search(pos -> isAt(pos, 4, 5)), EYES, 1.0F);
        assertEquals(0.0F, opening(4));
        LongSet leaves = new LongOpenHashSet();
        sight.collect(EYES.subtract(1.0, 0.0, 0.0), EYES.add(AHEAD), true, 0.0, leaves);
        sight.clear();
        assertEquals(0.0F, opening(4));
    }

    @Test
    void noOpeningIsSudden() {
        FoliageSearch foliage = LeavesLevel.search(pos -> isAt(pos, 1, 1));
        look(foliage, EYES, 0.1F);
        assertTrue(opening(1) < 0.2F, "open by " + opening(1) + " after 0.1 s");
        look(foliage, EYES, 0.2F);
        assertFalse(opening(1) > 0.9F, "open by " + opening(1) + " after 0.3 s");
        look(foliage, EYES, 0.2F);
        assertEquals(1.0F, opening(1), 0.01F);
    }

    /** The camera follows the body a frame after it: until then, everything in between would be read. */
    @Test
    void nothingOpensOnTheWayOfATeleport() {
        look(LeavesLevel.search(pos -> isAt(pos, 1, 1)), EYES, 1.0F);
        FoliageSearch elsewhere = LeavesLevel.search(pos -> {
            throw new AssertionError("reads " + pos);
        });
        sight.find(elsewhere, EYES, EYES.add(1000.0, 0.0, 1000.0));
        assertEquals(0.0F, opening(1));
    }

    /** Follows the camera by ticks of 0.05 s, with three frames each. */
    private void look(FoliageSearch foliage, Vec3 eyes, float seconds) {
        Vec3 body = eyes.add(AHEAD);
        for (int tick = 0; tick < Math.round(seconds * 20.0F); tick++) {
            sight.find(foliage, eyes, body);
            for (int frame = 0; frame < 3; frame++) {
                sight.advance(eyes, body, 0.05F / 3.0F);
            }
        }
    }

    private float opening(int x) {
        return sight.opening(BlockPos.asLong(x, 0, 0));
    }

    private static boolean isAt(BlockPos pos, int from, int to) {
        return pos.getY() == 0 && pos.getZ() == 0 && pos.getX() >= from && pos.getX() <= to;
    }
}
