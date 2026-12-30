package com.payangar.softleaves.foliage;

import com.payangar.softleaves.mixin.UntintedParticleLeavesBlockAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What others hear and see of an entity moving through foliage, sent by the server. */
final class FoliageEffects {
    /** Below this speed, too subtle to rustle; low enough that sneaking sheds the occasional leaf. */
    private static final double MIN_SPEED = 0.02;

    /** Entering foliage this fast sounds like breaking leaves: above a sprint, only falls and crashes. */
    private static final double CRASH_SPEED = 0.5;

    /** Leaves shed per tick: {@code speed * (LINEAR + QUADRATIC * speed)}, sparse unless falling. */
    private static final double SHED_LINEAR = 2.0;

    private static final double SHED_QUADRATIC = 6.0;
    private static final int MAX_SHED = 16;

    /**
     * Upward speed of a shed leaf: the lower of two lines, so that a small jump lofts leaves about
     * two blocks and only a long fall sends them high.
     */
    private static final double FLING_LOW_SLOPE = 1.4;

    private static final double FLING_HIGH_BASE = 0.15;
    private static final double FLING_HIGH_SLOPE = 0.18;
    private static final double MAX_FLING = 0.7;

    private FoliageEffects() {}

    static void play(
            ServerLevel level, Entity entity, BlockState state, BlockPos pos, Vec3 movement, boolean entering) {
        double speed = movement.length();
        if (speed <= MIN_SPEED) {
            return;
        }
        rustle(level, entity.getRandom(), state.getSoundType(), pos, speed, entering);
        shedLeaves(level, entity, state, pos, movement, speed);
    }

    private static void rustle(
            ServerLevel level, RandomSource random, SoundType sound, BlockPos pos, double speed, boolean entering) {
        SoundEvent event;
        double volume;
        if (entering && speed >= CRASH_SPEED) {
            event = sound.getBreakSound();
            volume = Math.min(1.0, 0.4 + speed * 0.2);
        } else if (random.nextFloat() < speed) {
            event = sound.getStepSound();
            volume = Math.min(0.55, 0.1 + speed * 0.35);
        } else {
            return;
        }
        float pitch = sound.getPitch() * (0.9F + random.nextFloat() * 0.2F);
        level.playSound(null, pos, event, SoundSource.BLOCKS, (float) volume, pitch);
    }

    private static void shedLeaves(
            ServerLevel level, Entity entity, BlockState state, BlockPos pos, Vec3 movement, double speed) {
        RandomSource random = entity.getRandom();
        int count = Math.min(MAX_SHED, roundRandomly(random, speed * (SHED_LINEAR + SHED_QUADRATIC * speed)));
        if (count == 0) {
            return;
        }
        ParticleOptions leaf = leafOf(state, level, pos);
        double fling = Math.min(speed * FLING_LOW_SLOPE, FLING_HIGH_BASE + speed * FLING_HIGH_SLOPE);
        double spread = Math.min(speed * 2.0, 1.6);
        AABB box = entity.getBoundingBox();
        for (int i = 0; i < count; i++) {
            // From where the entity brushes the block: a point of its box, clamped into the block.
            double x = Mth.clamp(Mth.lerp(random.nextDouble(), box.minX, box.maxX), pos.getX(), pos.getX() + 1.0);
            double y = Mth.clamp(Mth.lerp(random.nextDouble(), box.minY, box.maxY), pos.getY(), pos.getY() + 1.0);
            double z = Mth.clamp(Mth.lerp(random.nextDouble(), box.minZ, box.maxZ), pos.getZ(), pos.getZ() + 1.0);
            double up = Math.min(MAX_FLING, fling * (0.8 + random.nextDouble() * 0.5));
            // Upward always beats sideways, so that no leaf darts off flat.
            double maxSide = up * 0.7;
            double sideX = Mth.clamp(movement.x * 0.4 + (random.nextDouble() - 0.5) * spread, -maxSide, maxSide);
            double sideZ = Mth.clamp(movement.z * 0.4 + (random.nextDouble() - 0.5) * spread, -maxSide, maxSide);
            // A count of 0 sends one particle with this velocity.
            level.sendParticles(leaf, x, y, z, 0, sideX, up, sideZ, 1.0);
        }
    }

    private static int roundRandomly(RandomSource random, double value) {
        int floor = (int) value;
        return random.nextFloat() < value - floor ? floor + 1 : floor;
    }

    /** The falling leaf of the block: its own, or one of the biome's colour. */
    private static ParticleOptions leafOf(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.getBlock() instanceof UntintedParticleLeavesBlock block) {
            return ((UntintedParticleLeavesBlockAccessor) block).softleaves$leafParticle();
        }
        int color = level.getBiome(pos).value().getFoliageColor();
        // A dedicated server does not load the foliage colormap, which then reads as 0.
        boolean unknown = (color & 0xFFFFFF) == 0;
        return ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, unknown ? FoliageColor.FOLIAGE_DEFAULT : color);
    }
}
