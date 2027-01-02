package com.payangar.softleaves.client.foliage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.GameBootstrap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
    void onlyAWholeBlockIsNotOpenAir() {
        Vec3 from = new Vec3(0.5, 0.5, 0.5);
        Vec3 to = new Vec3(2.5, 0.5, 0.5);
        for (Block open : List.of(Blocks.OAK_FENCE, Blocks.SNOW, Blocks.OAK_SLAB, Blocks.CHEST)) {
            assertEquals(1.0, LeavesLevel.search(pos -> pos.getX() != 1, open).airBetween(from, to), 1.0E-9, "" + open);
        }
        assertEquals(0.0, LeavesLevel.search(pos -> pos.getX() != 1, Blocks.OAK_LOG).airBetween(from, to), 1.0E-9);
    }

    private LongSet around(Vec3 feet, double height, double reach) {
        LongSet found = new LongOpenHashSet();
        foliage.collect(feet, height, reach, found);
        return found;
    }

    @Test
    void foliageEndsWhereItsLeavesDo() {
        BlockPos edge = new BlockPos(0, 5, 5);
        assertEquals(Set.of(Direction.WEST), foliage.openSides(edge));
        assertEquals(Set.of(), foliage.openSides(edge.east()));
        // Those that cover only a part of the side, or are seen through.
        for (Block other : List.of(Blocks.SNOW, Blocks.STONE_SLAB, Blocks.OAK_FENCE, Blocks.GLASS)) {
            assertEquals(
                    Set.of(Direction.WEST),
                    LeavesLevel.search(pos -> pos.getX() >= 0, other).openSides(edge),
                    other.toString());
        }
    }
}
