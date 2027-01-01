package com.payangar.softleaves.mixin.client;

import com.payangar.softleaves.client.moving.DatedMesh;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the date of a mesh until it is displayed. */
@Mixin(CompiledSectionMesh.class)
abstract class CompiledSectionMeshMixin implements DatedMesh {
    @Unique
    private long softleaves$startedAt;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void softleaves$keepDate(
            TranslucencyPointOfView pointOfView, SectionCompiler.Results results, CallbackInfo ci) {
        softleaves$startedAt = ((DatedMesh) (Object) results).softleaves$startedAt();
    }

    @Override
    public long softleaves$startedAt() {
        return softleaves$startedAt;
    }
}
