package com.payangar.softleaves.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.particle.FallingLeavesParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Throws the falling leaves that are given a velocity, which vanilla's leaves ignore. The ambient
 * ones have none, and keep falling as in vanilla.
 */
@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
    /** A vanilla leaf has no friction and almost no gravity: thrown, it would rise forever. */
    @Unique
    private static final float SOFTLEAVES$GRAVITY = 0.012F;

    /** Spends the throw in about ten ticks, then the leaf flutters down. */
    @Unique
    private static final float SOFTLEAVES$FRICTION = 0.92F;

    @ModifyReturnValue(method = "makeParticle", at = @At("RETURN"))
    private Particle softleaves$throwLeaf(
            Particle particle,
            @Local(argsOnly = true, ordinal = 3) double xSpeed,
            @Local(argsOnly = true, ordinal = 4) double ySpeed,
            @Local(argsOnly = true, ordinal = 5) double zSpeed) {
        if (particle instanceof FallingLeavesParticle && (xSpeed != 0.0 || ySpeed != 0.0 || zSpeed != 0.0)) {
            particle.setParticleSpeed(xSpeed, ySpeed, zSpeed);
            ((ParticleAccessor) particle).softleaves$setGravity(SOFTLEAVES$GRAVITY);
            ((ParticleAccessor) particle).softleaves$setFriction(SOFTLEAVES$FRICTION);
        }
        return particle;
    }
}
