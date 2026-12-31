package com.payangar.softleaves.mixin.client;

import com.payangar.softleaves.client.moving.MovingLeaves;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells when a section shows a new mesh, and when the work on it started: vanilla and Sodium both say it
 * here, and no loader has an event for it.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "removeTransientBlocksInSection", at = @At("HEAD"))
    private void softleaves$onMeshDisplayed(long sectionNode, long compileTaskStartTimeNs, CallbackInfo ci) {
        MovingLeaves.INSTANCE.onMeshDisplayed(sectionNode, compileTaskStartTimeNs);
    }
}
