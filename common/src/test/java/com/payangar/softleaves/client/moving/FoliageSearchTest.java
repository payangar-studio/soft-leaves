package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.GameBootstrap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FoliageSearchTest {
    @BeforeAll
    static void bootstrap() {
        GameBootstrap.run();
    }

    /** Leaves everywhere from x = 0 on, air before. */
    private final FoliageSearch foliage = new FoliageSearch(new BlockGetter() {
        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return (pos.getX() < 0 ? Blocks.AIR : Blocks.OAK_LEAVES).defaultBlockState();
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinY() {
            return -64;
        }
    });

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

    private LongSet around(Vec3 feet, double height, double reach) {
        LongSet found = new LongOpenHashSet();
        foliage.collect(feet, height, reach, found);
        return found;
    }
}
