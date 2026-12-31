package com.payangar.softleaves.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Narrows the view a little while the head is in foliage, within the "FOV Effects" option. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    @ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
    private float softleaves$narrowInFoliage(float modifier, @Local(argsOnly = true) float effectScale) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        BlockPos eyes = BlockPos.containing(self.getEyePosition());
        boolean inFoliage = self.level().getBlockState(eyes).getBlock() instanceof LeavesBlock;
        return inFoliage ? modifier * Mth.lerp(effectScale, 1.0F, 0.93F) : modifier;
    }
}
