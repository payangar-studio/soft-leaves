package com.payangar.softleaves.mixin.client;

import com.payangar.softleaves.client.moving.DatedMesh;
import com.payangar.softleaves.client.moving.MovingLeaves;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells when a section shows a new mesh, and when the work on it started: no loader has an event for it. */
@Mixin(SectionOcclusionGraph.class)
abstract class SectionOcclusionGraphMixin {
    @Inject(method = "schedulePropagationFrom", at = @At("HEAD"))
    private void softleaves$onMeshDisplayed(SectionRenderDispatcher.RenderSection section, CallbackInfo ci) {
        long startedAt = section.getSectionMesh() instanceof DatedMesh mesh ? mesh.softleaves$startedAt() : 0L;
        MovingLeaves.INSTANCE.onMeshDisplayed(section.getSectionNode(), startedAt);
    }
}
