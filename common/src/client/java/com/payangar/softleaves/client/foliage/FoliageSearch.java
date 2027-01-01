package com.payangar.softleaves.client.foliage;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds the leaves blocks of a level around points, bodies and springs. */
public record FoliageSearch(BlockGetter level) {
    /** A point this far from open air in every direction, in blocks, is as deep as it gets. */
    private static final int MAX_DEPTH = 3;

    public boolean isLeaves(BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof LeavesBlock;
    }

    /** Whether foliage ends at this block: a trunk is part of it. */
    private boolean isOpenAir(BlockPos pos) {
        return !isLeaves(pos) && !level.getBlockState(pos).canOcclude();
    }

    /** Adds the leaves blocks closer than {@code reach} to an upright segment. */
    public void collect(Vec3 feet, double height, double reach, LongSet into) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(feet.y - reach); y <= Mth.floor(feet.y + height + reach); y++) {
            for (int x = Mth.floor(feet.x - reach); x <= Mth.floor(feet.x + reach); x++) {
                for (int z = Mth.floor(feet.z - reach); z <= Mth.floor(feet.z + reach); z++) {
                    if (reaches(feet, height, reach, x, y, z) && isLeaves(pos.set(x, y, z))) {
                        into.add(pos.asLong());
                    }
                }
            }
        }
    }

    /** Whether a block has a point closer than {@code reach} to an upright segment. */
    public static boolean reaches(Vec3 feet, double height, double reach, int x, int y, int z) {
        double dx = feet.x - Math.clamp(feet.x, x, x + 1.0);
        double dy = Math.max(0.0, Math.max(y - (feet.y + height), feet.y - (y + 1.0)));
        double dz = feet.z - Math.clamp(feet.z, z, z + 1.0);
        return dx * dx + dy * dy + dz * dz < reach * reach;
    }

    public boolean touches(AABB box) {
        return depthOf(box) > 0.0;
    }

    /** How far a box is into the leaves block it is deepest in, 0 when it touches none. */
    public double depthOf(AABB box) {
        double deepest = 0.0;
        for (BlockPos pos : BlockPos.betweenClosed(box)) {
            double dx = Math.min(box.maxX, pos.getX() + 1.0) - Math.max(box.minX, pos.getX());
            double dy = Math.min(box.maxY, pos.getY() + 1.0) - Math.max(box.minY, pos.getY());
            double dz = Math.min(box.maxZ, pos.getZ() + 1.0) - Math.max(box.minZ, pos.getZ());
            double depth = Math.min(dy, Math.min(dx, dz));
            if (depth > deepest && isLeaves(pos)) {
                deepest = depth;
            }
        }
        return deepest;
    }

    /** How far a point in foliage is from the closest open air, 0 out of it. Never jumps from a point to the next. */
    public float depthOf(Vec3 point) {
        BlockPos center = BlockPos.containing(point);
        if (!isLeaves(center)) {
            return 0.0F;
        }
        double closest = MAX_DEPTH * MAX_DEPTH;
        for (BlockPos pos : around(center, MAX_DEPTH)) {
            double squared = squaredDistance(pos, point);
            if (squared < closest) {
                if (isOpenAir(pos)) {
                    closest = squared;
                }
            }
        }
        return (float) Math.sqrt(closest);
    }

    /** How far the closest leaves are from a point, up to {@code most}. */
    public double distanceTo(Vec3 point, double most) {
        double closest = most * most;
        for (BlockPos pos : around(BlockPos.containing(point), Mth.ceil(most))) {
            double squared = squaredDistance(pos, point);
            if (squared < closest && isLeaves(pos)) {
                closest = squared;
            }
        }
        return Math.sqrt(closest);
    }

    /** How much of the way from a point to another goes through open air, in blocks. Never jumps as they move. */
    public double airBetween(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        BlockPos pos = BlockPos.containing(from);
        double air = 0.0;
        double at = 0.0;
        while (at < 1.0) {
            double next = 1.0;
            Direction.Axis crossed = null;
            for (Direction.Axis axis : Direction.Axis.VALUES) {
                double step = way.get(axis);
                if (step != 0.0) {
                    double border = (pos.get(axis) + (step > 0.0 ? 1.0 : 0.0) - from.get(axis)) / step;
                    if (border < next) {
                        next = border;
                        crossed = axis;
                    }
                }
            }
            if (isOpenAir(pos)) {
                air += (next - at) * length;
            }
            if (crossed != null) {
                pos = pos.relative(crossed, way.get(crossed) > 0.0 ? 1 : -1);
            }
            at = next;
        }
        return air;
    }

    /**
     * Whether the closest corner to a point, among those of the halves of the blocks, is closed in: no open air
     * touches it.
     *
     * @param pos the block the point is given from
     */
    public boolean isClosedIn(BlockPos pos, float x, float y, float z) {
        int halfX = Math.round(2.0F * x);
        int halfY = Math.round(2.0F * y);
        int halfZ = Math.round(2.0F * z);
        for (BlockPos touched : BlockPos.betweenClosed(
                pos.offset(Math.floorDiv(halfX - 1, 2), Math.floorDiv(halfY - 1, 2), Math.floorDiv(halfZ - 1, 2)),
                pos.offset(Math.floorDiv(halfX, 2), Math.floorDiv(halfY, 2), Math.floorDiv(halfZ, 2)))) {
            if (isOpenAir(touched)) {
                return false;
            }
        }
        return true;
    }

    private static Iterable<BlockPos> around(BlockPos center, int reach) {
        return BlockPos.betweenClosed(center.offset(-reach, -reach, -reach), center.offset(reach, reach, reach));
    }

    /** From a point to a block, 0 inside. */
    public static double squaredDistance(BlockPos pos, Vec3 point) {
        double dx = point.x - Math.clamp(point.x, pos.getX(), pos.getX() + 1.0);
        double dy = point.y - Math.clamp(point.y, pos.getY(), pos.getY() + 1.0);
        double dz = point.z - Math.clamp(point.z, pos.getZ(), pos.getZ() + 1.0);
        return dx * dx + dy * dy + dz * dz;
    }
}
