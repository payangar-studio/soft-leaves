package com.payangar.softleaves.foliage;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.mixin.EntityMovementAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The passage of one entity through foliage: brakes it, and has it rustle and shed leaves. */
public final class FoliagePassage {
    private static final double MIN_SPEED = 1.0E-4;

    /** How far apart the movement is checked for foliage, in blocks. */
    private static final double STEP = 0.5;

    private int lastTick = Integer.MIN_VALUE;

    /** Whether others have yet to hear it enter: the server may carry a player in before their movement comes. */
    private boolean entering;

    /**
     * Applies the foliage at {@code pos} to {@code entity}, once per tick however many blocks it touches.
     *
     * @param recorded what the game recorded of its movements this tick
     */
    public void tick(
            Entity entity, List<EntityMovementAccessor> recorded, BlockState state, Level level, BlockPos pos) {
        if (entity.tickCount == lastTick) {
            return;
        }
        Vec3 movement = movementOf(entity);
        boolean moves = movement.length() >= MIN_SPEED;
        // What carries a player tells no movement of theirs: the known one is all there is.
        boolean told = entity.isClientAuthoritative() && !entity.isPassenger();
        List<Vec3> steps = told ? toldSteps(entity, recorded) : List.of(movement);
        if (!moves && (!told || steps.isEmpty())) {
            return;
        }
        // An air gap between two layers of a canopy counts as a new entry.
        entering |= entity.tickCount != lastTick + 1;
        lastTick = entity.tickCount;

        if (moves) {
            brake(entity, level, movement);
        }
        if (level instanceof ServerLevel serverLevel && !steps.isEmpty()) {
            FoliageEffects.play(serverLevel, entity, state, pos, steps, entering);
            entering = false;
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

    /**
     * The movements a client told since the last tick: none, or several, as the network brings them. The
     * known movement is only the last one, and stays until the next.
     */
    private static List<Vec3> toldSteps(Entity entity, List<EntityMovementAccessor> recorded) {
        List<Vec3> steps = new ArrayList<>();
        for (EntityMovementAccessor step : recorded.subList(0, toldCount(entity.oldPosition(), recorded))) {
            Vec3 movement = step.softleaves$getTo().subtract(step.softleaves$getFrom());
            if (movement.length() >= MIN_SPEED) {
                steps.add(movement);
            }
        }
        return steps;
    }

    /**
     * How many of the recorded movements the client told. They lead to where the tick of the server starts,
     * and may have gone through it before; from there on, the server goes on by itself.
     */
    private static int toldCount(Vec3 start, List<EntityMovementAccessor> recorded) {
        for (int i = recorded.size() - 1; i >= 0; i--) {
            if (recorded.get(i).softleaves$getTo().distanceTo(start) < MIN_SPEED) {
                return i + 1;
            }
        }
        // The client may end a movement a little off where the server would.
        for (int i = 0; i < recorded.size(); i++) {
            if (recorded.get(i).softleaves$getFrom().equals(start)) {
                return i;
            }
        }
        return recorded.size();
    }

    private static void brake(Entity entity, Level level, Vec3 movement) {
        boolean falling = movement.y < 0.0;
        // The shift key, not the crouching pose: a dive counts even without room to crouch.
        boolean diving = falling && entity.isShiftKeyDown() && !entity.onGround();
        // Whatever is small would always be buried.
        boolean buried = entity instanceof LivingEntity
                && isFoliage(level, entity.blockPosition())
                && isFoliage(level, BlockPos.containing(entity.getEyePosition()));
        double share = shareInFoliage(entity, level, movement);
        double resistance = CommonEntrypoint.resistance(level.isClientSide());
        double whole = FoliageDrag.of(FoliageDrag.WHOLE, share, buried, diving, resistance);

        Vec3 velocity = entity.getDeltaMovement();
        // Only a body jumps: whatever is thrown is slowed along its way.
        entity.setDeltaMovement(
                entity instanceof LivingEntity
                        ? FoliageDrag.brake(
                                velocity,
                                FoliageDrag.of(FoliageDrag.WAY, share, buried, diving, resistance),
                                FoliageDrag.of(FoliageDrag.FALL, share, buried, diving, resistance))
                        : velocity.scale(1.0 - whole));
        // The momentum foliage absorbs softens the landing. A dive cuts through instead of resting
        // on the leaves: it keeps its whole fall distance.
        if (falling && !diving && entity.fallDistance > 0.0) {
            entity.fallDistance *= 1.0 - whole;
        }
    }

    /** How much of its movement an entity did in foliage: a fast one may only have reached it at the end. */
    private static double shareInFoliage(Entity entity, Level level, Vec3 movement) {
        AABB body = FoliageShedding.bodyOf(entity);
        int steps = Mth.ceil(movement.length() / STEP);
        int inside = 0;
        for (int i = 0; i < steps; i++) {
            AABB at = body.move(movement.scale(-(double) i / steps));
            inside += BlockPos.betweenClosedStream(at).anyMatch(pos -> isFoliage(level, pos)) ? 1 : 0;
        }
        return Math.max(1, inside) / (double) steps;
    }

    private static boolean isFoliage(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof LeavesBlock;
    }
}
