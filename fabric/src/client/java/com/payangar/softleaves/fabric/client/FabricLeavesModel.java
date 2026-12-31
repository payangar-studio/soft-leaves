package com.payangar.softleaves.fabric.client;

import com.payangar.softleaves.client.moving.MovingLeaves;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The model of a leaves block, with no quads in the mesh while {@link MovingLeaves} draws the block. */
final class FabricLeavesModel extends WrapperBlockStateModel {
    FabricLeavesModel(BlockStateModel wrapped) {
        super(wrapped);
    }

    @Override
    public void emitQuads(
            QuadEmitter emitter,
            BlockAndTintGetter level,
            BlockPos pos,
            BlockState state,
            RandomSource random,
            Predicate<@Nullable Direction> cullTest) {
        if (!MovingLeaves.INSTANCE.isLeftOut(level, pos)) {
            super.emitQuads(emitter, level, pos, state, random, cullTest);
        }
    }

    @Override
    public @Nullable Object createGeometryKey(
            BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return MovingLeaves.INSTANCE.isLeftOut(level, pos)
                ? null
                : super.createGeometryKey(level, pos, state, random);
    }
}
