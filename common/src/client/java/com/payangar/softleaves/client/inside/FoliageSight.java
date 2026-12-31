package com.payangar.softleaves.client.inside;

import com.payangar.softleaves.client.foliage.FoliageSearch;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * In third person, how far each foliage opens before the body. Leaves that touch are one foliage: it opens
 * as the camera comes close to any of them. Only the first one on the line of sight does: the body may be
 * hidden in another one behind it, which stays closed.
 */
public final class FoliageSight {
    /** A foliage starts to open this far from the camera, in blocks, and is open at the second distance. */
    private static final float FROM = 3.0F;

    private static final float TO = 1.0F;

    /** Its leaves leave the mesh this much sooner: building it again takes a few frames. */
    private static final double SOONER = 0.7;

    /** At least this long from closed to open: the camera itself may jump. */
    private static final float SECONDS = 0.4F;

    /** Looked for this far around the line of sight, to find the leaves that join two parts of a foliage. */
    private static final int MARGIN = 5;

    /** The shader opens a cone this wide at the camera, in blocks, and wider by the second at the body. */
    private static final double WIDTH = 0.8;

    private static final double WIDENING = 1.8;

    /** A block this much out of the cone is still on the line of sight. */
    private static final double HALF_BLOCK = 0.5;

    /** The leaves this far out of the cone leave the mesh, and more once it has to be built again anyway. */
    private static final double SLACK = 0.1;

    private static final double FAR_SLACK = 0.8;

    /** Farther than this from the body, in blocks, the camera has yet to follow it through a teleport. */
    private static final double FARTHEST = 16.0;

    private static final int UNSEEN = Integer.MAX_VALUE;

    /** The number of the foliage each block is in. */
    private Long2IntOpenHashMap foliages = new Long2IntOpenHashMap();

    /** Kept for each block: a foliage may be cut in two, or joined to another. */
    private Long2FloatOpenHashMap openings = new Long2FloatOpenHashMap();

    /** From the camera to each foliage. */
    private float[] distances = new float[0];

    /** The same, by its leaves on the line of sight only. */
    private float[] onSight = new float[0];

    private float closestOnSight;

    public void clear() {
        foliages = new Long2IntOpenHashMap();
        openings = new Long2FloatOpenHashMap();
        distances = new float[0];
        onSight = new float[0];
    }

    /** Finds each foliage around the line from the camera to the body, each tick. */
    public void find(FoliageSearch search, Vec3 eyes, Vec3 body) {
        if (eyes.distanceTo(body) > FARTHEST) {
            clear();
            return;
        }
        Long2IntOpenHashMap found = new Long2IntOpenHashMap();
        found.defaultReturnValue(-1);
        for (BlockPos pos : BlockPos.betweenClosed(
                BlockPos.containing(
                        Math.min(eyes.x, body.x) - MARGIN,
                        Math.min(eyes.y, body.y) - MARGIN,
                        Math.min(eyes.z, body.z) - MARGIN),
                BlockPos.containing(
                        Math.max(eyes.x, body.x) + MARGIN,
                        Math.max(eyes.y, body.y) + MARGIN,
                        Math.max(eyes.z, body.z) + MARGIN))) {
            if (search.isLeaves(pos)) {
                found.put(pos.asLong(), UNSEEN);
            }
        }
        Long2FloatOpenHashMap opened = new Long2FloatOpenHashMap(found.size());
        int count = 0;
        for (long start : found.keySet().toLongArray()) {
            if (found.get(start) == UNSEEN) {
                keepOpenings(number(start, count++, found), opened);
            }
        }
        foliages = found;
        openings = opened;
        distances = new float[count];
        onSight = new float[count];
        measure(eyes, body);
    }

    /** Gives its number to a block and to all the leaves it touches, one after the other. */
    private static LongArrayList number(long start, int number, Long2IntOpenHashMap found) {
        LongArrayList foliage = LongArrayList.of(start);
        found.put(start, number);
        for (int i = 0; i < foliage.size(); i++) {
            for (Direction direction : Direction.values()) {
                long next = BlockPos.offset(foliage.getLong(i), direction);
                if (found.get(next) == UNSEEN) {
                    found.put(next, number);
                    foliage.add(next);
                }
            }
        }
        return foliage;
    }

    /** The leaves the camera discovers are as open as the rest of their foliage. */
    private void keepOpenings(LongArrayList foliage, Long2FloatOpenHashMap into) {
        float sum = 0.0F;
        int known = 0;
        for (long pos : foliage) {
            if (openings.containsKey(pos)) {
                sum += openings.get(pos);
                known++;
            }
        }
        float opening = known == 0 ? 0.0F : sum / known;
        for (long pos : foliage) {
            into.put(pos, openings.getOrDefault(pos, opening));
        }
    }

    private void measure(Vec3 eyes, Vec3 body) {
        Arrays.fill(distances, Float.MAX_VALUE);
        Arrays.fill(onSight, Float.MAX_VALUE);
        closestOnSight = Float.MAX_VALUE;
        Vec3 sight = body.subtract(eyes);
        double far = sight.length();
        Vec3 ahead = sight.normalize();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Long2IntMap.Entry entry : foliages.long2IntEntrySet()) {
            int foliage = entry.getIntValue();
            float distance = (float) Math.sqrt(FoliageSearch.squaredDistance(at.set(entry.getLongKey()), eyes));
            distances[foliage] = Math.min(distances[foliage], distance);
            Vec3 center = Vec3.atCenterOf(at).subtract(eyes);
            double along = center.dot(ahead);
            // Not behind the camera: halfway out of a foliage, the next one is the first.
            if (along > 0.0
                    && along < far
                    && center.subtract(ahead.scale(along)).length()
                            < WIDTH + HALF_BLOCK + WIDENING * along / far) {
                onSight[foliage] = Math.min(onSight[foliage], distance);
                closestOnSight = Math.min(closestOnSight, distance);
            }
        }
    }

    /** Follows the camera for a frame. */
    public void advance(Vec3 eyes, Vec3 body, float seconds) {
        if (foliages.isEmpty()) {
            return;
        }
        measure(eyes, body);
        float most = seconds / SECONDS;
        for (Long2IntMap.Entry entry : foliages.long2IntEntrySet()) {
            int foliage = entry.getIntValue();
            float wanted =
                    isBehind(foliage) ? 0.0F : Mth.clamp((FROM - distances[foliage]) / (FROM - TO), 0.0F, 1.0F);
            float opening = openings.get(entry.getLongKey());
            openings.put(entry.getLongKey(), Mth.clamp(wanted, opening - most, opening + most));
        }
    }

    /** Whether another foliage comes first on the line of sight. */
    private boolean isBehind(int foliage) {
        return onSight[foliage] < Float.MAX_VALUE && onSight[foliage] > closestOnSight;
    }

    /** From 0 to 1: how much the leaves of this block vanish where they hide the body. */
    public float opening(long pos) {
        return Mth.smoothstep(openings.get(pos));
    }

    /**
     * Adds the leaves before the body whose foliage is open, or about to be.
     *
     * @param far whether to add more of them: turning the camera sweeps through foliage
     */
    public void collect(Vec3 eyes, Vec3 body, boolean far, double slack, LongSet into) {
        Vec3 sight = body.subtract(eyes);
        double squared = sight.lengthSqr();
        for (long packed : foliages.keySet()) {
            boolean mayOpen =
                    openings.get(packed) > 0.0F || distances[foliages.get(packed)] < FROM + SOONER + slack;
            if (!mayOpen) {
                continue;
            }
            BlockPos pos = BlockPos.of(packed);
            double part = Mth.clamp(Vec3.atCenterOf(pos).subtract(eyes).dot(sight) / squared, 0.0, 1.0);
            double within = WIDTH + WIDENING * part + (far ? FAR_SLACK : SLACK) + slack;
            if (FoliageSearch.squaredDistance(pos, eyes.add(sight.scale(part))) < within * within) {
                into.add(packed);
            }
        }
    }
}
