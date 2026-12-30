package com.payangar.softleaves.foliage;

import com.payangar.softleaves.CommonEntrypoint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The passage of one entity through foliage: brakes it, and has it rustle and shed leaves. */
public final class FoliagePassage {
    private static final double MIN_SPEED = 1.0E-4;

    private int lastTick = Integer.MIN_VALUE;

    /** Applies the foliage at {@code pos} to {@code entity}, once per tick however many blocks it touches. */
    public void tick(Entity entity, BlockState state, Level level, BlockPos pos) {
        if (entity.tickCount == lastTick) {
            return;
        }
        Vec3 movement = movementOf(entity);
        double speed = movement.length();
        if (speed < MIN_SPEED) {
            return;
        }
        // An air gap between two layers of a canopy counts as a new entry.
        boolean entering = entity.tickCount != lastTick + 1;
        lastTick = entity.tickCount;

        brake(entity, level, movement, speed);
        if (level instanceof ServerLevel serverLevel) {
            FoliageEffects.play(serverLevel, entity, state, pos, movement, entering);
        }
    }

    /**
     * The actual movement of this tick. The delta movement will not do: an entity on the ground
     * keeps a residual gravity there, which would pass for motion.
     */
    private static Vec3 movementOf(Entity entity) {
        return entity.isClientAuthoritative()
                ? entity.getKnownMovement()
                : entity.position().subtract(entity.oldPosition());
    }

    private static void brake(Entity entity, Level level, Vec3 movement, double speed) {
        boolean falling = movement.y < 0.0;
        // The shift key, not the crouching pose: a dive counts even without room to crouch.
        boolean diving = falling && entity.isShiftKeyDown() && !entity.onGround();
        boolean buried = isFoliage(level, entity.blockPosition())
                && isFoliage(level, BlockPos.containing(entity.getEyePosition()));
        double drag = FoliageDrag.of(speed, buried, diving, CommonEntrypoint.resistance(level.isClientSide()));

        entity.setDeltaMovement(entity.getDeltaMovement().scale(1.0 - drag));
        // The momentum foliage absorbs softens the landing. A dive cuts through instead of resting
        // on the leaves: it keeps its whole fall distance.
        if (falling && !diving && entity.fallDistance > 0.0) {
            entity.fallDistance *= 1.0 - drag;
        }
    }

    private static boolean isFoliage(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof LeavesBlock;
    }
}
