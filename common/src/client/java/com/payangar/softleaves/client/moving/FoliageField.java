package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.client.foliage.FoliageSearch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * How far foliage is pushed at any point: damped springs left along the way of whatever goes through it.
 * They stand in the world rather than on the blocks, so that neighbouring blocks move together.
 */
final class FoliageField {
    static final int MAX_SPRINGS = 32;

    /** How far around a body foliage moves, in blocks. */
    static final float MARGIN = 0.65F;

    /** How far apart springs are left, in blocks. */
    static final float SPACING = 0.4F;

    /** How far foliage opens around a body walking through it, in blocks. */
    private static final float OPENING = 0.5F;

    /** How much of it, for a body that stands still and at the highest speed. */
    private static final float STILL_FORCE = 0.35F;

    private static final float MAX_FORCE = 1.7F;

    /** Half of the way between them is reached at this speed, in blocks per second. */
    private static final float FORCE_HALF_SPEED = 3.2F;

    /** How far foliage is dragged along at most, in blocks, and the speed that gives half of it. */
    private static final float MAX_LEAN = 0.3F;

    private static final float LEAN_HALF_SPEED = 7.0F;

    /** For how long, and how much harder, something already gone keeps pushing: foliage takes longer to move. */
    private static final float STRIKE_SECONDS = 0.1F;

    private static final float STRIKE_PUSH = 1.7F;

    /** The springs together never push farther than this, in blocks. */
    private static final float LIMIT = 0.5F;

    /** The longest step of the simulation, in seconds: beyond, a held spring diverges. */
    private static final float STEP = 0.01F;

    private final List<Spring> springs = new ArrayList<>();

    /**
     * A body in foliage, this frame.
     *
     * @param speed in blocks per second
     * @param momentum a speed too: that of the entry for an instant, then that of the passage
     * @param depth from 0 when it only touches a block to 1 once well inside
     */
    record Pusher(Vec3 feet, float height, float radius, Vec3 speed, float momentum, float depth) {}

    static final class Spring {
        final Vec3 at;

        /** Beyond this distance, the spring moves nothing. */
        final float radius;

        /** How far foliage opens around it, and which way it leans. */
        final Vector3f lean = new Vector3f();

        float height;
        float open;
        private final Vector3f leanSpeed = new Vector3f();
        private final Vector3f targetLean = new Vector3f();
        private float openSpeed;
        private float targetOpen;
        private float targetHeight;

        /** How much a body holds it, from 0 to 1. */
        private float held;

        /** For how long it is still struck, in seconds. */
        private float struck;

        private Spring(Vec3 at, float height, float radius) {
            this.at = at;
            this.height = height;
            this.targetHeight = height;
            this.radius = radius;
        }

        private void release() {
            held = 0.0F;
            targetOpen = 0.0F;
            targetLean.zero();
        }

        private void push(float share, float opening, Vec3 speed) {
            held = Math.min(1.0F, share);
            targetOpen = opening;
            float lean = share * MAX_LEAN / ((float) speed.length() + LEAN_HALF_SPEED);
            targetLean.set((float) speed.x, (float) speed.y, (float) speed.z).mul(lean);
        }

        private void step(float seconds) {
            // Held: stiff, follows the body. Let go: loose, swings back past its rest.
            float stiffness = Mth.lerp(held, 90.0F, 320.0F);
            float damping = Mth.lerp(held, 9.0F, 26.0F);
            openSpeed += ((targetOpen - open) * stiffness - openSpeed * damping) * seconds;
            open += openSpeed * seconds;
            leanSpeed.set(
                    leanSpeed.x + ((targetLean.x - lean.x) * stiffness - leanSpeed.x * damping) * seconds,
                    leanSpeed.y + ((targetLean.y - lean.y) * stiffness - leanSpeed.y * damping) * seconds,
                    leanSpeed.z + ((targetLean.z - lean.z) * stiffness - leanSpeed.z * damping) * seconds);
            lean.fma(seconds, leanSpeed);
            height += (targetHeight - height) * Math.min(1.0F, 12.0F * seconds);
        }

        private boolean isAtRest() {
            return held < 0.001F
                    && Math.abs(open) + lean.length() < 0.004F
                    && Math.abs(openSpeed) + leanSpeed.length() < 0.04F;
        }
    }

    List<Spring> springs() {
        return Collections.unmodifiableList(springs);
    }

    void clear() {
        springs.clear();
    }

    /** Moves the springs on by a frame, pushed by the bodies there are. */
    void advance(List<Pusher> pushers, float seconds) {
        for (Spring spring : springs) {
            if (spring.struck > 0.0F) {
                spring.struck -= seconds;
            } else {
                spring.release();
            }
        }
        pushers.forEach(this::push);
        for (float left = seconds; left > 0.0F; left -= STEP) {
            float step = Math.min(left, STEP);
            springs.forEach(spring -> spring.step(step));
        }
        springs.removeIf(Spring::isAtRest);
    }

    private void push(Pusher pusher) {
        if (nearest(pusher.feet) == null && springs.size() < MAX_SPRINGS) {
            springs.add(new Spring(pusher.feet, pusher.height, pusher.radius));
        }
        // The springs around the body share its push, so that it stays even as the body moves on.
        float total = 0.0F;
        for (Spring spring : springs) {
            total += closeness(spring, pusher.feet);
        }
        for (Spring spring : springs) {
            float share = pusher.depth * closeness(spring, pusher.feet) / Math.max(1.0F, total);
            if (share > spring.held) {
                // The body may crouch or stand up in place.
                spring.targetHeight = pusher.height;
                spring.push(share, share * OPENING * force(pusher.momentum), pusher.speed);
            }
        }
    }

    /**
     * Something small and fast goes through a point, and is gone the next frame.
     *
     * @param speed in blocks per second
     * @param size 1 for a body as wide as a player
     */
    void strike(Vec3 at, float radius, Vec3 speed, float size) {
        Spring struck = nearest(at);
        if (struck == null) {
            if (springs.size() == MAX_SPRINGS) {
                return;
            }
            struck = new Spring(at, 0.0F, radius);
            springs.add(struck);
        }
        float share = size * STRIKE_PUSH;
        float opening = share * OPENING * force((float) speed.length());
        if (opening >= struck.targetOpen) {
            struck.struck = STRIKE_SECONDS;
            struck.push(share, opening, speed);
            struck.held = 1.0F;
        }
    }

    /** The spring that stands for a point, or null when one has to be left there. */
    private Spring nearest(Vec3 point) {
        Spring nearest = null;
        double least = SPACING;
        for (Spring spring : springs) {
            double distance = spring.at.distanceTo(point);
            if (distance <= least) {
                nearest = spring;
                least = distance;
            }
        }
        return nearest;
    }

    private static float closeness(Spring spring, Vec3 feet) {
        return Mth.clamp(1.0F - (float) spring.at.distanceTo(feet) / (2.0F * SPACING), 0.0F, 1.0F);
    }

    private static float force(float speed) {
        return Mth.lerp(speed / (speed + FORCE_HALF_SPEED), STILL_FORCE, MAX_FORCE);
    }

    /** Whether foliage moves anywhere in a block. */
    boolean reaches(BlockPos pos) {
        for (Spring spring : springs) {
            if (FoliageSearch.reaches(spring.at, spring.height, spring.radius, pos.getX(), pos.getY(), pos.getZ())) {
                return true;
            }
        }
        return false;
    }

    /** How far foliage is pushed at a point. The shaders hold the same formula, in {@code foliage_vertex.glsl}. */
    Vector3f displacement(Vec3 point) {
        Vector3f sum = new Vector3f();
        Vector3f push = new Vector3f();
        for (Spring spring : springs) {
            Vec3 offset = point.subtract(spring.at);
            push.set(offset.x, offset.y - Mth.clamp(offset.y, 0.0, spring.height), offset.z);
            float squared = push.lengthSquared();
            float reach = spring.radius * spring.radius;
            if (squared < reach) {
                float weight = 1.0F - squared / reach;
                push.mul(spring.open / (Mth.sqrt(squared) + 0.15F)).add(spring.lean);
                sum.fma(weight * weight, push);
            }
        }
        return sum.mul(LIMIT / (LIMIT + sum.length()));
    }
}
