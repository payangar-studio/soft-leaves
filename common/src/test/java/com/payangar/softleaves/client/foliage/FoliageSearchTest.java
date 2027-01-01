package com.payangar.softleaves.client.foliage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.GameBootstrap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FoliageSearchTest {
    @BeforeAll
    static void bootstrap() {
        GameBootstrap.run();
    }

    private final FoliageSearch foliage = LeavesLevel.search(pos -> pos.getX() >= 0);

    @Test
    void onlyTheLeavesWithinReachAreFound() {
        assertEquals(LongSet.of(BlockPos.asLong(0, 0, 0)), around(new Vec3(-0.4, 0.5, 0.5), 0.0, 0.45));
        assertEquals(LongSet.of(), around(new Vec3(-0.5, 0.5, 0.5), 0.0, 0.45));
    }

    @Test
    void leavesAreFoundAllAlongABody() {
        assertEquals(
                LongSet.of(BlockPos.asLong(0, 0, 0), BlockPos.asLong(0, 1, 0), BlockPos.asLong(0, 2, 0)),
                around(new Vec3(-0.4, 0.5, 0.5), 1.8, 0.45));
    }

    @Test
    void aBoxIsAsDeepAsInItsDeepestBlock() {
        assertEquals(0.1, foliage.depthOf(new AABB(-0.5, 0.2, 0.2, 0.1, 0.8, 0.8)), 1.0E-9);
        assertFalse(foliage.touches(new AABB(-0.6, 0.2, 0.2, 0.0, 0.8, 0.8)));
        assertTrue(foliage.touches(new AABB(-0.5, 0.2, 0.2, 0.1, 0.8, 0.8)));
    }

    @Test
    void aPointIsAsDeepAsItIsFarFromOpenAir() {
        assertEquals(0.0F, foliage.depthOf(new Vec3(-0.1, 0.5, 0.5)));
        assertEquals(0.25F, foliage.depthOf(new Vec3(0.25, 0.5, 0.5)), 1.0E-6F);
        assertEquals(1.75F, foliage.depthOf(new Vec3(1.75, 0.5, 0.5)), 1.0E-6F);
        assertEquals(3.0F, foliage.depthOf(new Vec3(9.5, 0.5, 0.5)), 1.0E-6F);
    }

    @Test
    void theClosestLeavesAreLookedForUpToADistance() {
        assertEquals(0.5, foliage.distanceTo(new Vec3(-0.5, 0.5, 0.5), 0.7), 1.0E-9);
        assertEquals(0.7, foliage.distanceTo(new Vec3(-0.9, 0.5, 0.5), 0.7), 1.0E-9);
        assertEquals(0.0, foliage.distanceTo(new Vec3(0.5, 0.5, 0.5), 0.7), 1.0E-9);
    }

    @Test
    void theAirOnTheWayIsMeasured() {
        FoliageSearch gap = LeavesLevel.search(pos -> pos.getX() != 1);
        assertEquals(0.0, gap.airBetween(new Vec3(0.5, 0.5, 0.5), new Vec3(-3.5, 2.5, 1.5)), 1.0E-9);
        assertEquals(1.0, gap.airBetween(new Vec3(0.5, 0.5, 0.5), new Vec3(2.5, 0.5, 0.5)), 1.0E-9);
        assertEquals(1.0, gap.airBetween(new Vec3(2.5, 0.5, 0.5), new Vec3(0.5, 0.5, 0.5)), 1.0E-9);
        assertEquals(Math.sqrt(2.0), gap.airBetween(new Vec3(0.5, 0.5, 0.5), new Vec3(2.5, 2.5, 0.5)), 1.0E-9);
        assertEquals(0.25, gap.airBetween(new Vec3(1.25, 0.5, 0.5), new Vec3(1.5, 0.5, 0.5)), 1.0E-9);
    }

    @Test
    void aCornerIsClosedInWhenNoOpenAirTouchesIt() {
        BlockPos edge = BlockPos.ZERO;
        assertFalse(foliage.isClosedIn(edge, 0.0F, 0.5F, 0.5F));
        assertTrue(foliage.isClosedIn(edge, 0.5F, 0.0F, 1.0F));
        assertTrue(foliage.isClosedIn(edge, 1.0F, 1.0F, 1.0F));
        assertFalse(foliage.isClosedIn(new BlockPos(1, 0, 0), -1.0F, 0.0F, 0.0F));
        FoliageSearch single = LeavesLevel.search(BlockPos.ZERO::equals);
        assertFalse(single.isClosedIn(edge, 1.0F, 0.5F, 0.5F));
    }

    private LongSet around(Vec3 feet, double height, double reach) {
        LongSet found = new LongOpenHashSet();
        foliage.collect(feet, height, reach, found);
        return found;
    }
}
