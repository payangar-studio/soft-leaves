package com.payangar.softleaves.foliage;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What others hear and see of an entity moving through foliage, sent by the server. */
final class FoliageEffects {
    /** Below this speed, too subtle to rustle; low enough that sneaking sheds the occasional leaf. */
    private static final double MIN_SPEED = 0.02;

    /** Entering foliage this fast sounds like breaking leaves: above a sprint, only falls and crashes. */
    private static final double CRASH_SPEED = 0.5;

    private FoliageEffects() {}

    /** @param steps the movements the entity made this tick, in order */
    static void play(
            ServerLevel level, Entity entity, BlockState state, BlockPos pos, List<Vec3> steps, boolean entering) {
        double speed = steps.stream().mapToDouble(Vec3::length).max().orElse(0.0);
        if (speed <= MIN_SPEED) {
            return;
        }
        rustle(level, entity.getRandom(), soundOf(state), pos, speed, entering);
        AABB body = FoliageShedding.tearingBodyOf(entity);
        for (Vec3 step : steps.reversed()) {
            if (step.length() > MIN_SPEED) {
                shedLeaves(level, body, step, entity.getRandom());
            }
            body = body.move(step.reverse());
        }
    }

    /** Most leaves have the sounds of grass: their rustle would pass for footsteps. */
    private static SoundType soundOf(BlockState leaves) {
        SoundType own = leaves.getSoundType();
        return own == SoundType.GRASS ? SoundType.CHERRY_LEAVES : own;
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

    private static void shedLeaves(ServerLevel level, AABB body, Vec3 movement, RandomSource random) {
        for (FoliageShedding.Leaf leaf : FoliageShedding.shed(level, body, movement, random)) {
            Vec3 at = leaf.position();
            Vec3 velocity = leaf.velocity();
            // A count of 0 sends one particle with this velocity.
            level.sendParticles(
                    new BlockParticleOption(TornLeaf.TYPE, leaf.state()),
                    at.x,
                    at.y,
                    at.z,
                    0,
                    velocity.x,
                    velocity.y,
                    velocity.z,
                    1.0);
        }
    }
}
