package com.payangar.softleaves.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets mobs path through leaves, which vanilla blocks whatever their collision. They get the type
 * vanilla gives a block without collision. Flying mobs use the same method.
 */
@Mixin(WalkNodeEvaluator.class)
abstract class WalkNodeEvaluatorMixin {
    @ModifyReturnValue(method = "getPathTypeFromState", at = @At("RETURN"))
    private static PathType softleaves$passableLeaves(PathType original, BlockGetter level, BlockPos pos) {
        if (original != PathType.LEAVES) {
            return original;
        }
        return level.getFluidState(pos).is(FluidTags.WATER) ? PathType.WATER : PathType.OPEN;
    }
}
