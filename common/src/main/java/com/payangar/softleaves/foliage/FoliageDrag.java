package com.payangar.softleaves.foliage;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How much foliage brakes a mover, as the fraction of its velocity removed each tick. It is the same at
 * every speed: what goes twice as fast goes through twice as much foliage, slowing down on the way.
 */
public final class FoliageDrag {
    private static final double BASE = 0.33;

    /** Foliage at both the feet and the eyes brakes harder. */
    private static final double BURIED_MULTIPLIER = 1.8;

    /** What is left of the drag for a mover that dives, slipping between the leaves. */
    private static final double DIVE_MULTIPLIER = 0.30;

    /** Whatever the configured resistance, foliage lets the mover through. */
    private static final double MAX_CONFIGURED = 0.95;

    /** The upward speed of a plain jump. */
    private static final double JUMP = 0.42;

    private FoliageDrag() {}

    /**
     * The velocity a drag leaves to a body that can jump. A jump rises as high as in the open, or foliage a block deep could
     * not be climbed out of: only what is faster than a jump is braked on the way up.
     */
    public static Vec3 brake(Vec3 velocity, double drag) {
        double kept = 1.0 - drag;
        double free = Mth.clamp(velocity.y, 0.0, JUMP);
        return new Vec3(velocity.x * kept, free + (velocity.y - free) * kept, velocity.z * kept);
    }

    /**
     * @param share how much of the movement of this tick was in foliage, from 0 to 1
     * @param buried whether the mover has foliage at both its feet and its eyes
     * @param diving whether the mover sneaks while falling
     * @param resistance the configured multiplier
     */
    public static double of(double share, boolean buried, boolean diving, double resistance) {
        double drag = buried ? BASE * BURIED_MULTIPLIER : BASE;
        if (diving) {
            drag *= DIVE_MULTIPLIER;
        }
        return 1.0 - Math.pow(1.0 - Math.min(MAX_CONFIGURED, drag * resistance), share);
    }
}
