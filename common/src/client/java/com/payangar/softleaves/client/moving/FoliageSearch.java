package com.payangar.softleaves.client.moving;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds the leaves blocks of a level around bodies and springs. */
record FoliageSearch(BlockGetter level) {
    boolean isLeaves(BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof LeavesBlock;
    }

    /** Adds the leaves blocks closer than {@code reach} to an upright segment. */
    void collect(Vec3 feet, double height, double reach, LongSet into) {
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
    static boolean reaches(Vec3 feet, double height, double reach, int x, int y, int z) {
        double dx = feet.x - Mth.clamp(feet.x, x, x + 1.0);
        double dy = Math.max(0.0, Math.max(y - (feet.y + height), feet.y - (y + 1.0)));
        double dz = feet.z - Mth.clamp(feet.z, z, z + 1.0);
        return dx * dx + dy * dy + dz * dz < reach * reach;
    }

    boolean touches(AABB box) {
        return depthOf(box) > 0.0;
    }

    /** How far a box is into the leaves block it is deepest in, 0 when it touches none. */
    double depthOf(AABB box) {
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
}
