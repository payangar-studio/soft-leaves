package com.payangar.softleaves.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.payangar.softleaves.client.foliage.FoliageShade;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Puts what stands in foliage in its shade. */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
    @ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
    private int softleaves$shade(
            int light, @Local(argsOnly = true) Entity entity, @Local(argsOnly = true) float partialTick) {
        return FoliageShade.shade(entity, partialTick, light);
    }
}
