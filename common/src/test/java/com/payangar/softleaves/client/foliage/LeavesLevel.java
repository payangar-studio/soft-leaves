package com.payangar.softleaves.client.foliage;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/** A level of leaves, and of one other block: air unless told. */
public record LeavesLevel(Predicate<BlockPos> leaves, Block other) implements BlockGetter {
    public static FoliageSearch search(Predicate<BlockPos> leaves) {
        return search(leaves, Blocks.AIR);
    }

    public static FoliageSearch search(Predicate<BlockPos> leaves, Block other) {
        return new FoliageSearch(new LeavesLevel(leaves, other));
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return (leaves.test(pos) ? Blocks.OAK_LEAVES : other).defaultBlockState();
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
}
