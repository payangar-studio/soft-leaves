package com.payangar.softleaves.client.inside;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/**
 * The leaves that brush past the eyes. They are held in the world around them: moving or turning sweeps
 * them over the edges of the screen, the right way. Once the eyes stop, those that were passing go on with
 * their momentum, and fall: no other comes, and none stays.
 */
final class BrushingLeaves {
    /** How many there are around the eyes at their most: they come as fast as the others leave. */
    private static final int MOST = 140;

    /** The different leaves there are to draw. */
    static final int LOOKS = 4;

    /** How far from the eyes they are, along each axis, and farther down for those that fall. */
    static final float REACH = 0.65F;

    private static final float REACH_DOWN = 1.6F * REACH;

    /** Below this speed, in blocks per second, the eyes have stopped. */
    static final float STILL_SPEED = 0.5F;

    /** The eyes going farther than this in a frame, in blocks, is a teleport. */
    private static final double TELEPORT = 1.0;

    /** The speed of the eyes is taken over about this long, in seconds. */
    private static final double SPEED_SECONDS = 0.06;

    /** Leaves pass this much faster than the eyes move. */
    private static final float FLOW = 1.5F;

    /** How long they take to slow down with the eyes, in seconds: a bit longer, for the eyes stop at once. */
    private static final float FLOW_BRAKING = 0.12F;

    /**
     * When the eyes stop, up to this many of those that were passing brake in sight and fall there: most of
     * them after a run, one or so after a step.
     */
    static final int MOST_FALLING = 8;

    /** The speed of a run in foliage, in blocks per second, and how long it takes to have its momentum. */
    private static final float RUN_SPEED = 3.3F;

    private static final float MOMENTUM_SECONDS = 0.5F;

    /** How long the air takes to brake a falling leaf, in seconds: the first that keeps it on the screen. */
    private static final float[] BRAKING = {0.2F, 0.14F, 0.09F, 0.05F, 0.03F};

    /** The same for the others, which shrink away as they go on. */
    private static final float FADING_BRAKING = 0.6F;

    private static final float FADING_SECONDS = 0.25F;
    private static final float FALL_SPEED = 1.0F;

    /** Closer to the eyes than this, a leaf is not drawn, and one that brakes stays a bit farther. */
    private static final float NEAREST = 0.1F;

    private static final float NEAREST_FALL = 0.15F;

    /** Half of the height of the screen over the distance to it, at a field of view of 70 degrees. */
    private static final float FOCAL = 1.43F;

    private enum State {
        PASSING,
        FALLING,
        FADING
    }

    /** A leaf on the way of the eyes. Its place is in the world: turning them does not move it. */
    static final class Leaf {
        Vec3 at = Vec3.ZERO;
        private State state = State.PASSING;
        private int look;
        private int turns;
        private float grown;

        /** Its own movement once let go, in blocks per second, and how long the air takes to brake it. */
        private Vec3 flight = Vec3.ZERO;

        private float braking;

        /** Since it was let go, in seconds. */
        private float age;

        private float tilt;
        private float driftX;
        private float driftZ;
        private float phase;

        boolean isPassing() {
            return state == State.PASSING;
        }
    }

    /**
     * A leaf to draw.
     *
     * @param x from the middle of the screen, in halves of its height, to the right
     * @param y the same, down
     * @param scale of its texture, against the one of the vignette
     * @param angle in radians
     * @param shade how bright it is: the closest are the darkest, against the light
     */
    record OnScreen(float x, float y, float scale, float angle, int look, float shade) {}

    final List<Leaf> leaves = new ArrayList<>();
    private final RandomSource random;
    private Vec3 lastEyes = Vec3.ZERO;

    /** The leaves the way of the eyes still has to bring. */
    private float due;

    /** Of the eyes, in blocks per second. */
    private Vec3 velocity = Vec3.ZERO;

    /** Where the eyes go, or went before they stopped. */
    private Vec3 way = Vec3.ZERO;

    /** How fast leaves pass the eyes, in blocks per second: never faster as the eyes slow down. */
    float flow;

    /** The speed the eyes have kept for a while, in blocks per second. */
    private float momentum;

    private boolean still = true;

    BrushingLeaves(RandomSource random) {
        this.random = random;
    }

    void clear() {
        leaves.clear();
        due = 0.0F;
        velocity = Vec3.ZERO;
        flow = 0.0F;
        momentum = 0.0F;
    }

    boolean isEmpty() {
        return leaves.isEmpty();
    }

    /**
     * Follows the eyes for a frame.
     *
     * @param rotation of the camera
     * @param aspect the width of the screen over its height
     * @param amount how many leaves come, from 0 to 1
     */
    void advance(Vec3 eyes, Quaternionfc rotation, float aspect, float amount, float seconds) {
        Vec3 moved = eyes.subtract(lastEyes);
        lastEyes = eyes;
        if (moved.lengthSqr() > TELEPORT * TELEPORT) {
            clear();
            moved = Vec3.ZERO;
        }
        if (seconds <= 0.0F) {
            return;
        }
        velocity = velocity.lerp(moved.scale(1.0 / seconds), 1.0 - Math.exp(-seconds / SPEED_SECONDS));
        float speed = (float) velocity.length();
        flow = Math.max(FLOW * speed, flow * (float) Math.exp(-seconds / FLOW_BRAKING));
        boolean stopped = speed < STILL_SPEED;
        if (!stopped) {
            way = velocity.scale(1.0 / speed);
            if (amount > 0.0F) {
                float kept = Mth.lerp(1.0F - (float) Math.exp(-seconds / MOMENTUM_SECONDS), momentum, speed);
                momentum = Math.max(momentum, kept);
            }
            enter(eyes, amount * seconds);
        }
        Vec3 pass = way.scale(speed - flow);
        if (stopped && !still) {
            letGo(eyes, rotation, aspect, pass);
        }
        still = stopped;
        for (Leaf leaf : leaves) {
            move(leaf, pass, seconds);
        }
        leaves.removeIf(leaf -> leaf.state == State.FADING && leaf.age > FADING_SECONDS || isOut(leaf.at.subtract(eyes)));
    }

    private static boolean isOut(Vec3 from) {
        return Math.abs(from.x) > REACH || Math.abs(from.z) > REACH || from.y > REACH || from.y < -REACH_DOWN;
    }

    /** The space the eyes move into brings its leaves, from its far side. */
    private void enter(Vec3 eyes, float amount) {
        double x = Math.abs(way.x);
        double y = Math.abs(way.y);
        double all = x + y + Math.abs(way.z);
        // As many for each stretch of the way: they come one after the other, not in waves.
        due += (float) (amount * MOST * all * flow / (2.0F * REACH));
        for (; due >= 1.0F; due--) {
            double axis = random.nextDouble() * all;
            boolean alongX = axis < x;
            boolean alongY = !alongX && axis < x + y;
            Leaf leaf = new Leaf();
            leaf.at = eyes.add(
                    alongX ? Math.signum(way.x) * REACH * 0.98 : anywhere(),
                    alongY ? Math.signum(way.y) * REACH * 0.98 : anywhere(),
                    !alongX && !alongY ? Math.signum(way.z) * REACH * 0.98 : anywhere());
            leaf.look = random.nextInt(LOOKS);
            leaf.turns = random.nextInt(4);
            leaf.driftX = 0.3F * (random.nextFloat() - 0.5F);
            leaf.driftZ = 0.3F * (random.nextFloat() - 0.5F);
            leaf.phase = random.nextFloat() * Mth.TWO_PI;
            leaves.add(leaf);
        }
    }

    private double anywhere() {
        return (2.0 * random.nextDouble() - 1.0) * REACH;
    }

    /** The first leaves that can brake before they leave the screen fall, the others go on and fade. */
    private void letGo(Vec3 eyes, Quaternionfc rotation, float aspect, Vec3 pass) {
        int left = Math.round(MOST_FALLING * Math.min(1.0F, momentum / RUN_SPEED) - 0.25F);
        momentum = 0.0F;
        due = 0.0F;
        // One hardly there would grow in place.
        leaves.removeIf(leaf -> leaf.isPassing() && leaf.grown < 0.3F);
        for (Leaf leaf : leaves) {
            if (!leaf.isPassing()) {
                continue;
            }
            // Each keeps its own part of the momentum.
            leaf.flight = pass.scale(0.6 + 0.4 * random.nextFloat());
            leaf.braking = left > 0 ? brakingInSight(leaf, eyes, rotation, aspect) : FADING_BRAKING;
            leaf.state = leaf.braking == FADING_BRAKING ? State.FADING : State.FALLING;
            left -= leaf.state == State.FALLING ? 1 : 0;
        }
    }

    private static float brakingInSight(Leaf leaf, Vec3 eyes, Quaternionfc rotation, float aspect) {
        for (float braking : BRAKING) {
            Vector3f rest = seen(leaf.at.add(leaf.flight.scale(braking)), eyes, rotation);
            float away = -rest.z;
            if (away > NEAREST_FALL && Mth.length(rest.x / aspect, rest.y) * FOCAL < 0.95F * away) {
                return braking;
            }
        }
        return FADING_BRAKING;
    }

    /** From the eyes: x to the right, y up, z behind. */
    private static Vector3f seen(Vec3 at, Vec3 eyes, Quaternionfc rotation) {
        return rotation.conjugate(new Quaternionf()).transform(at.subtract(eyes).toVector3f());
    }

    /** Past the eyes with the others, or on its own: carried by its momentum, then down as a leaf does. */
    private static void move(Leaf leaf, Vec3 pass, float seconds) {
        if (leaf.isPassing()) {
            leaf.at = leaf.at.add(pass.scale(seconds));
            return;
        }
        leaf.age += seconds;
        leaf.flight = leaf.flight.scale(Math.exp(-seconds / leaf.braking));
        // It spins as long as it flies.
        leaf.tilt += Math.signum(leaf.driftX) * 2.0F * (float) leaf.flight.length() * seconds;
        float swing = Mth.cos(leaf.phase + leaf.age * 4.0F);
        float fall = FALL_SPEED * Math.min(1.0F, leaf.age * 3.0F) * (1.0F + 0.3F * swing);
        Vec3 drift = new Vec3(leaf.driftX * (1.0F + 1.5F * swing), -fall, leaf.driftZ * (1.0F + 1.5F * swing));
        leaf.at = leaf.at.add(leaf.flight.add(drift).scale(seconds));
    }

    /** Gives the leaves to draw. They leave the middle of the screen clear. */
    void show(Vec3 eyes, Quaternionfc rotation, float aspect, Consumer<OnScreen> screen) {
        for (Leaf leaf : leaves) {
            Vector3f at = seen(leaf.at, eyes, rotation);
            float away = -at.z;
            if (away < NEAREST) {
                continue;
            }
            float x = at.x / away * FOCAL;
            float y = -at.y / away * FOCAL;
            // 1 on the ellipse that touches the four edges.
            float outwards = Mth.length(x / aspect, y);
            float grown = (float) Mth.smoothstep(Mth.clamp((outwards - 0.5F) / 0.4F, 0.0F, 1.0F))
                    * (float) Mth.smoothstep(Mth.clamp((REACH - away) / 0.2F, 0.0F, 1.0F));
            // Once let go, it leaves the screen by moving out: it does not shrink where it is.
            leaf.grown = leaf.isPassing() ? grown : Math.max(leaf.grown, grown);
            float scale = leaf.grown * Mth.clamp(0.55F / away, 1.25F, 2.0F);
            if (leaf.state == State.FADING) {
                scale *= Math.max(0.0F, 1.0F - leaf.age / FADING_SECONDS);
            }
            // Seen from above, it fades into the foliage below.
            scale *= Mth.clamp((float) (leaf.at.y - eyes.y + REACH_DOWN) / 0.3F, 0.0F, 1.0F);
            if (scale < 0.03F || outwards > 2.5F) {
                continue;
            }
            float sway = 0.5F * Mth.sin(leaf.phase + leaf.age * 4.0F) * Math.min(1.0F, leaf.age * 2.0F);
            screen.accept(new OnScreen(
                    x,
                    y,
                    scale,
                    leaf.turns * Mth.HALF_PI + leaf.tilt + sway,
                    leaf.look,
                    Mth.clamp(0.6F + away, 0.7F, 1.15F)));
        }
    }
}
