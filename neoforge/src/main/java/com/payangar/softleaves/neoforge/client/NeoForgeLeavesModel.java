package com.payangar.softleaves.neoforge.client;

import com.payangar.softleaves.client.moving.MovingLeaves;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import org.jspecify.annotations.Nullable;

/** The model of a leaves block, with no parts in the mesh while {@link MovingLeaves} draws the block. */
final class NeoForgeLeavesModel extends DelegateBlockStateModel {
    NeoForgeLeavesModel(BlockStateModel delegate) {
        super(delegate);
    }

    @Override
    public void collectParts(
            BlockAndTintGetter level,
            BlockPos pos,
            BlockState state,
            RandomSource random,
            List<BlockStateModelPart> parts) {
        if (!MovingLeaves.INSTANCE.isLeftOut(level, pos)) {
            super.collectParts(level, pos, state, random, parts);
        }
    }

    @Override
    public @Nullable Object createGeometryKey(
            BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return MovingLeaves.INSTANCE.isLeftOut(level, pos)
                ? null
                : delegate.createGeometryKey(level, pos, state, random);
    }
}
