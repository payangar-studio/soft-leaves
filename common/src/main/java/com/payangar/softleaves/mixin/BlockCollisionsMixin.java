package com.payangar.softleaves.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Completes {@link LeavesBlockMixin} for the movers that query collisions without naming
 * themselves, which the block takes for a question about its shape. Particles do: without this,
 * the leaves flung inside a canopy would freeze against it.
 */
@Mixin(BlockCollisions.class)
abstract class BlockCollisionsMixin {
    @WrapOperation(
            method = "computeNext",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/phys/shapes/CollisionContext;getCollisionShape(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/CollisionGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape softleaves$passThroughLeaves(
            CollisionContext context,
            BlockState state,
            CollisionGetter level,
            BlockPos pos,
            Operation<VoxelShape> original) {
        return state.getBlock() instanceof LeavesBlock ? Shapes.empty() : original.call(context, state, level, pos);
    }
}
