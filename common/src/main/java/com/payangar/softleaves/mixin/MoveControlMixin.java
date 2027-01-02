package com.payangar.softleaves.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps mobs from jumping on the spot inside leaves. A mob jumps out of the block it stands in when that
 * block has a collision, which it asks without naming itself: {@link LeavesBlockMixin} then answers with
 * the vanilla cube, and the answer is cached, so that only the caller can tell it is a mob.
 */
@Mixin(MoveControl.class)
abstract class MoveControlMixin {
    @WrapOperation(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/block/state/BlockState;getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape softleaves$nothingToJumpOver(
            BlockState state, BlockGetter level, BlockPos pos, Operation<VoxelShape> original) {
        return state.getBlock() instanceof LeavesBlock ? Shapes.empty() : original.call(state, level, pos);
    }
}
