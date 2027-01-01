package com.payangar.softleaves.client.particle;

import com.payangar.softleaves.mixin.UntintedParticleLeavesBlockAccessor;
import com.payangar.softleaves.mixin.client.ParticleEngineAccessor;
import com.payangar.softleaves.mixin.client.ParticleResourcesAccessor;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.FallingLeavesParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * A leaf torn off a block, in the look of the falling leaves of that block. Unlike them it can be thrown:
 * the air stops it within a second, then it swings down.
 */
public final class TornLeafParticle extends FallingLeavesParticle {
    /** Together, a fall of about a block per second. */
    private static final float GRAVITY = 0.008F;

    private static final float FRICTION = 0.88F;

    /** The swing from side to side: its push, in blocks per tick squared, and its pace, in radians per tick. */
    private static final double SWING = 0.015;

    private static final double SWING_PACE = 0.25;

    /** The throw goes straight: the swing takes over as the leaf loses its speed. */
    private static final double SWING_DELAY = 12.0;

    /** A leaf is not drawn closer to the eyes than this, in blocks: it would fill the view. */
    private static final float CLOSEST = 0.6F;

    private final double heading = random.nextDouble() * Math.TAU;
    private final double phase = random.nextDouble() * Math.TAU;
    private int flight;

    private TornLeafParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite, Fall fall) {
        super(level, x, y, z, sprite, 0.0F, fall.sideAcceleration, fall.swirl, fall.flowAway, fall.scale, 0.0F);
        gravity = GRAVITY;
        friction = FRICTION;
    }

    /** What vanilla gives its falling leaves: cherry petals are smaller, and drift. */
    private record Fall(float sideAcceleration, boolean swirl, boolean flowAway, float scale) {
        static final Fall LEAF = new Fall(10.0F, true, false, 2.0F);
        static final Fall PETAL = new Fall(2.0F, false, true, 1.0F);
    }

    /** Makes the leaf of the block the particle carries. */
    public static Particle create(
            BlockParticleOption options,
            ClientLevel level,
            double x,
            double y,
            double z,
            double xSpeed,
            double ySpeed,
            double zSpeed,
            RandomSource random) {
        BlockState state = options.getState();
        ParticleOptions falling = state.getBlock() instanceof UntintedParticleLeavesBlock
                ? ((UntintedParticleLeavesBlockAccessor) state.getBlock()).softleaves$leafParticle()
                : null;
        SpriteSet own = falling == null ? null : spritesOf(falling.getType());
        TornLeafParticle leaf = new TornLeafParticle(
                level,
                x,
                y,
                z,
                (own != null ? own : spritesOf(ParticleTypes.TINTED_LEAVES)).get(random),
                falling == ParticleTypes.CHERRY_LEAVES ? Fall.PETAL : Fall.LEAF);
        leaf.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        if (falling instanceof ColorParticleOption color) {
            leaf.setColor(color.getRed(), color.getGreen(), color.getBlue());
        } else if (own == null) {
            int color = colorOf(state, level, BlockPos.containing(x, y, z));
            leaf.setColor(ARGB.redFloat(color), ARGB.greenFloat(color), ARGB.blueFloat(color));
        }
        return leaf;
    }

    /** The colour of grey sprites: the tint of the block, or what stands for it on a map when it has none. */
    private static int colorOf(BlockState state, ClientLevel level, BlockPos pos) {
        BlockTintSource source = Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
        return source != null ? source.colorInWorld(state, level, pos) : state.getMapColor(level, pos).col;
    }

    /** The sprites of a particle type; the leaves of another mod may fall as one that has none. */
    private static @Nullable SpriteSet spritesOf(ParticleType<?> type) {
        ParticleEngineAccessor engine = (ParticleEngineAccessor) Minecraft.getInstance().particleEngine;
        Map<Identifier, ? extends SpriteSet> sprites =
                ((ParticleResourcesAccessor) engine.softleaves$resources()).softleaves$spriteSets();
        return sprites.get(BuiltInRegistries.PARTICLE_TYPE.getKey(type));
    }

    @Override
    public void tick() {
        double push = SWING * Math.min(1.0, flight / SWING_DELAY) * Math.cos(phase + flight * SWING_PACE);
        flight++;
        xd += Math.cos(heading) * push;
        zd += Math.sin(heading) * push;
        super.tick();
    }

    /** Vanilla freezes a particle that a block stops on its way up, as if it had landed. */
    @Override
    public void move(double x, double y, double z) {
        if (y > 0.0 && !level.noBlockCollision(null, getBoundingBox().expandTowards(0.0, y, 0.0))) {
            yd = 0.0;
            super.move(x, 0.0, z);
        } else {
            super.move(x, y, z);
        }
    }

    @Override
    protected void extractRotatedQuad(
            QuadParticleRenderState state, Quaternionf rotation, float x, float y, float z, float partialTick) {
        if (x * x + y * y + z * z > CLOSEST * CLOSEST) {
            super.extractRotatedQuad(state, rotation, x, y, z, partialTick);
        }
    }
}
