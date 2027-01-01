package com.payangar.softleaves.mixin.client;

import java.util.Map;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ParticleResources.class)
public interface ParticleResourcesAccessor {
    /** The sprites of each particle type, by its id. */
    @Accessor("spriteSets")
    Map<Identifier, ? extends SpriteSet> softleaves$spriteSets();
}
