package com.payangar.softleaves.mixin.client;

import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.renderer.LevelRenderer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How the terrain samples the atlas: the graphics options decide it, and those of mods like Sodium. */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("chunkLayerSampler")
    @Nullable GpuSampler softleaves$getChunkLayerSampler();
}
