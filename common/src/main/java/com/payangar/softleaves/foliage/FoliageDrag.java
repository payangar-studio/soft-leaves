package com.payangar.softleaves.foliage;

/** How much foliage brakes a mover, as the fraction of its velocity removed each tick. */
public final class FoliageDrag {
    private static final double BASE = 0.30;
    private static final double PER_SPEED = 0.15;
    /** A fall at terminal velocity is braked hard, but never stopped dead. */
    private static final double MAX = 0.70;

    /** Foliage at both the feet and the eyes brakes harder, up to its own maximum. */
    private static final double BURIED_MULTIPLIER = 1.8;

    private static final double MAX_BURIED = 0.90;

    /** What is left of the drag for a mover that dives, slipping between the leaves. */
    private static final double DIVE_MULTIPLIER = 0.30;

    /** Whatever the configured resistance, foliage lets the mover through. */
    private static final double MAX_CONFIGURED = 0.95;

    private FoliageDrag() {}

    /**
     * @param speed distance moved this tick, in blocks
     * @param buried whether the mover has foliage at both its feet and its eyes
     * @param diving whether the mover sneaks while falling
     * @param resistance the configured multiplier
     */
    public static double of(double speed, boolean buried, boolean diving, double resistance) {
        double drag = BASE + PER_SPEED * speed;
        drag = buried ? Math.min(MAX_BURIED, drag * BURIED_MULTIPLIER) : Math.min(MAX, drag);
        if (diving) {
            drag *= DIVE_MULTIPLIER;
        }
        return Math.min(MAX_CONFIGURED, drag * resistance);
    }
}
