package com.payangar.softleaves.mixin.client;

import java.util.Map;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ParticleResources.class)
public interface ParticleResourcesAccessor {
    /** The sprites of each particle type, by the key of its provider, which has its id. */
    @Accessor("SPRITE_SETS")
    static Map<ResourceKey<ParticleProvider<?>>, ? extends SpriteSet> softleaves$spriteSets() {
        throw new AssertionError();
    }
}
