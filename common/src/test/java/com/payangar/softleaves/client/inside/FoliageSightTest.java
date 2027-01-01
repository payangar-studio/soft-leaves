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
        // One long foliage, the camera in one end.
        look(LeavesLevel.search(pos -> isAt(pos, 0, 5)), EYES, 1.0F);
        assertEquals(1.0F, opening(0), 0.01F);
        assertEquals(opening(0), opening(5));
    }

    @Test
    void foliageStaysClosedHoweverCloseTheCameraIs() {
        look(LeavesLevel.search(pos -> isAt(pos, 1, 5)), EYES.add(0.49, 0.0, 0.0), 1.0F);
        assertEquals(0.0F, opening(1));
    }

    @Test
    void foliageClosesOnceTheCameraIsOut() {
        FoliageSearch foliage = LeavesLevel.search(pos -> isAt(pos, 0, 1));
        look(foliage, EYES, 1.0F);
        look(foliage, EYES.subtract(1.0, 0.0, 0.0), 1.0F);
        assertEquals(0.0F, opening(0));
    }

    /** Back and forth over the edge, the leaves would blink. */
    @Test
    void openFoliageStaysSoRightAtItsEdge() {
        FoliageSearch foliage = LeavesLevel.search(pos -> isAt(pos, 0, 1));
        look(foliage, EYES, 1.0F);
        look(foliage, EYES.subtract(0.6, 0.0, 0.0), 1.0F);
        assertEquals(1.0F, opening(0), 0.01F);
    }

    @Test
    void anotherFoliageOnTheLineOfSightStaysClosed() {
        look(LeavesLevel.search(pos -> isAt(pos, 0, 1) || isAt(pos, 3, 4)), EYES, 1.0F);
        assertEquals(1.0F, opening(0), 0.01F);
        assertEquals(0.0F, opening(3));
    }

    /** Building the mesh again takes a few frames: it starts before the camera is in. */
    @Test
    void leavesLeaveTheMeshAsTheCameraComesClose() {
        // Two ticks away for a player who turns fast.
        look(LeavesLevel.search(pos -> isAt(pos, 4, 5)), EYES, 0.1F);
        assertTrue(leavesOutOfMesh().contains(BlockPos.asLong(4, 0, 0)));
        look(LeavesLevel.search(pos -> isAt(pos, 5, 5)), EYES, 0.1F);
        assertTrue(leavesOutOfMesh().isEmpty());
    }

    private LongSet leavesOutOfMesh() {
        LongSet leaves = new LongOpenHashSet();
        sight.collect(EYES, EYES.add(AHEAD), false, 0.0, leaves);
        return leaves;
    }

    @Test
    void noOpeningIsSudden() {
        FoliageSearch foliage = LeavesLevel.search(pos -> isAt(pos, 0, 1));
        look(foliage, EYES, 0.1F);
        assertTrue(opening(0) < 0.2F, "open by " + opening(0) + " after 0.1 s");
        look(foliage, EYES, 0.2F);
        assertFalse(opening(0) > 0.9F, "open by " + opening(0) + " after 0.3 s");
        look(foliage, EYES, 0.2F);
        assertEquals(1.0F, opening(0), 0.01F);
    }

    /** The camera follows the body a frame after it: until then, everything in between would be read. */
    @Test
    void nothingOpensOnTheWayOfATeleport() {
        look(LeavesLevel.search(pos -> isAt(pos, 0, 1)), EYES, 1.0F);
        FoliageSearch elsewhere = LeavesLevel.search(pos -> {
            throw new AssertionError("reads " + pos);
        });
        sight.find(elsewhere, EYES, EYES.add(1000.0, 0.0, 1000.0));
        assertEquals(0.0F, opening(0));
    }

    /** Follows the camera by ticks of 0.05 s, with three frames each. */
    private void look(FoliageSearch foliage, Vec3 eyes, float seconds) {
        Vec3 body = eyes.add(AHEAD);
        for (int tick = 0; tick < Math.round(seconds * 20.0F); tick++) {
            sight.find(foliage, eyes, body);
            for (int frame = 0; frame < 3; frame++) {
                sight.advance(eyes, 0.05F / 3.0F);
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
