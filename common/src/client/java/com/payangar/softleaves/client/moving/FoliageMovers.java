package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.moving.FoliageField.Pusher;
import com.payangar.softleaves.foliage.FoliageShedding;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Whatever goes through foliage near the camera: found each tick, pushes the springs each frame. */
final class FoliageMovers {
    /** Farther than this from the camera, in blocks, a body leaves foliage still. */
    private static final double BODY_SIGHT = 16.0;

    /** The same for projectiles, shot from afar. */
    private static final double PROJECTILE_SIGHT = 32.0;

    /** The most of each kind. */
    private static final int MAX = 8;

    /** Slower, in blocks per tick, a projectile lies in foliage, or in a wall behind it. */
    private static final double LEAST_PROJECTILE_SPEED = 0.03;

    /** As wide as a player: smaller projectiles push less. */
    private static final double FULL_WIDTH = 0.6;

    /** Faster, in blocks per tick, a movement is a teleport. */
    static final double MAX_SPEED = 4.0;

    /** A body pushes in full once this deep in a block. */
    private static final double FULL_DEPTH = 0.25;

    /** Foliage brakes a body within a few ticks: its entry speed is felt this much longer. */
    private static final double MOMENTUM_SECONDS = 0.3;

    /** The springs push away from a segment within the body, this far from its feet and its head. */
    private static final double FEET = 0.2;

    static final double TICKS_PER_SECOND = 20.0;

    private FoliageSearch foliage;
    private List<LivingEntity> bodies = List.of();
    private List<Projectile> projectiles = List.of();

    /** In blocks per second, with the memory of the entry. */
    private final Map<LivingEntity, Float> momentums = new HashMap<>();

    /** Where each projectile was at the last frame. */
    private final Map<Projectile, Vec3> passed = new HashMap<>();

    void clear() {
        bodies = List.of();
        projectiles = List.of();
        momentums.clear();
        passed.clear();
    }

    /** Finds the nearest ones in foliage, or about to be within {@code lead} ticks. */
    void find(ClientLevel level, Vec3 eyes, int lead) {
        foliage = new FoliageSearch(level);
        bodies = nearest(
                level,
                LivingEntity.class,
                eyes,
                BODY_SIGHT,
                body -> !body.isSpectator()
                        && foliage.touches(body.getBoundingBox()
                                .expandTowards(speedOf(body).scale(lead))));
        projectiles = nearest(level, Projectile.class, eyes, PROJECTILE_SIGHT, projectile -> {
            Vec3 speed = speedOf(projectile);
            // One that went through foliage during this tick is still to be shown there.
            return speed.length() > LEAST_PROJECTILE_SPEED
                    && foliage.touches(FoliageShedding.bodyOf(projectile)
                            .expandTowards(speed.scale(lead))
                            .expandTowards(speed.reverse()));
        });
        momentums.keySet().retainAll(bodies);
        passed.keySet().retainAll(projectiles);
    }

    private static <E extends Entity> List<E> nearest(
            ClientLevel level, Class<E> kind, Vec3 eyes, double sight, Predicate<E> filter) {
        return level.getEntitiesOfClass(kind, AABB.ofSize(eyes, 2 * sight, 2 * sight, 2 * sight), filter).stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(eyes)))
                .limit(MAX)
                .toList();
    }

    /** Adds the leaves they can move, now and within {@code lead} ticks, and those up to {@code slack} farther. */
    void collect(int lead, double slack, LongSet into) {
        for (LivingEntity body : bodies) {
            Vec3 way = speedOf(body).scale(lead);
            Vec3 feet = body.position().add(0.0, FEET, 0.0);
            int steps = 1 + (int) way.length();
            for (int i = 0; i <= steps; i++) {
                Vec3 at = feet.add(way.scale((double) i / steps));
                foliage.collect(at, heightOf(body), radiusOf(body.getBoundingBox()) + slack, into);
            }
        }
        for (Projectile projectile : projectiles) {
            AABB body = FoliageShedding.bodyOf(projectile);
            Vec3 speed = speedOf(projectile);
            // From where the last frames of this tick still show it. Never far ahead: it bends, and falls.
            Vec3 from = body.getCenter().subtract(speed);
            Vec3 way = speed.scale(MovingLeaves.LEAD + 1.0);
            int steps = 1 + (int) (2.0 * way.length());
            for (int i = 0; i <= steps; i++) {
                foliage.collect(from.add(way.scale((double) i / steps)), 0.0, radiusOf(body) + slack, into);
            }
        }
    }

    /** Pushes the springs for a frame. */
    void push(FoliageField field, DeltaTracker frame, float seconds) {
        projectiles.forEach(projectile -> strike(field, projectile, partialOf(projectile, frame)));
        List<Pusher> pushers = new ArrayList<>();
        for (LivingEntity body : bodies) {
            Vec3 speed = speedOf(body).scale(TICKS_PER_SECOND);
            float faded = momentums.getOrDefault(body, 0.0F) * (float) Math.exp(-seconds / MOMENTUM_SECONDS);
            float momentum = Math.max((float) speed.length(), faded);
            momentums.put(body, momentum);
            Vec3 at = body.getPosition(partialOf(body, frame));
            AABB box = body.getBoundingBox().move(at.subtract(body.position()));
            double depth = body.isRemoved() ? 0.0 : foliage.depthOf(box);
            if (depth > 0.0) {
                pushers.add(new Pusher(
                        at.add(0.0, FEET, 0.0),
                        (float) heightOf(body),
                        radiusOf(box),
                        speed,
                        momentum,
                        (float) Mth.smoothstep((float) Math.min(1.0, depth / FULL_DEPTH))));
            }
        }
        field.advance(pushers, seconds);
    }

    /** A projectile pushes foliage all along its way since the last frame. */
    private void strike(FoliageField field, Projectile projectile, float partial) {
        AABB body = FoliageShedding.bodyOf(projectile);
        Vec3 at = body.getCenter().add(projectile.getPosition(partial).subtract(projectile.position()));
        Vec3 last = passed.put(projectile, at);
        if (last == null) {
            // Its first frame shows it some way into its tick already.
            last = body.getCenter().subtract(speedOf(projectile));
        }
        Vec3 way = at.subtract(last);
        Vec3 speed = speedOf(projectile).scale(TICKS_PER_SECOND);
        float size = (float) Math.min(1.0, Math.sqrt(body.getXsize() / FULL_WIDTH));
        int steps = Mth.ceil(way.length() / FoliageField.SPACING);
        for (int i = 1; i <= steps; i++) {
            Vec3 point = last.add(way.scale((double) i / steps));
            if (foliage.touches(body.move(point.subtract(body.getCenter())))) {
                field.strike(point, radiusOf(body), speed, size);
            }
        }
    }

    /** In blocks per tick, none for a teleport: the velocity of an entity is not known for the others' players. */
    static Vec3 speedOf(Entity entity) {
        if (isFrozen(entity)) {
            return Vec3.ZERO;
        }
        Vec3 speed = entity.position().subtract(entity.xOld, entity.yOld, entity.zOld);
        return speed.length() > MAX_SPEED ? Vec3.ZERO : speed;
    }

    /** How far through the tick the entity is shown. */
    private static float partialOf(Entity entity, DeltaTracker frame) {
        return frame.getGameTimeDeltaPartialTick(!isFrozen(entity));
    }

    /** Held by the tick command: it keeps the last movement it made. */
    private static boolean isFrozen(Entity entity) {
        return entity.level().tickRateManager().isEntityFrozen(entity);
    }

    private static float radiusOf(AABB body) {
        return (float) body.getXsize() / 2.0F + FoliageField.MARGIN;
    }

    private static double heightOf(LivingEntity body) {
        return Math.max(0.0, body.getBbHeight() - 2.0 * FEET);
    }
}
