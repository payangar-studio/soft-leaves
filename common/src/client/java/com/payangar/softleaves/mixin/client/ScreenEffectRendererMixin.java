package com.payangar.softleaves.mixin.client;

import com.payangar.softleaves.client.foliage.FoliageInterior;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the leaves block the camera is in, with the other effects of being inside a block. */
@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
    @Inject(method = "submit", at = @At("TAIL"))
    private void softleaves$submitFoliage(
            float partialTicks,
            SubmitNodeCollector collector,
            PlayerRenderState player,
            CameraRenderState camera,
            boolean hideGui,
            CallbackInfo ci) {
        if (camera.isFirstPerson && !camera.entityRenderState.isSleeping) {
            FoliageInterior.submit(collector);
        }
    }
}
