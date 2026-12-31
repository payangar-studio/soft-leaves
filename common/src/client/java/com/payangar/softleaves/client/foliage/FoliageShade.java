package com.payangar.softleaves.client.foliage;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The shade of foliage on what stands in it. Vanilla darkens the leaves themselves by their
 * neighbours, but lights an entity as if nothing were around.
 */
public final class FoliageShade {
    /** Foliage is at its darkest this deep, in blocks. */
    public static final float DARK_DEPTH = 2.2F;

    /** What is left of the light once covered by leaves: at the edge of foliage, and in its heart. */
    private static final float EDGE_LIGHT = 0.68F;

    private static final float HEART_LIGHT = 0.45F;

    /** Wider or taller than this, in blocks, a body is not hidden in foliage: no need to read all it covers. */
    private static final double GIANT = 8.0;

    private FoliageShade() {}

    /** The light of an entity, dimmed by the leaves around it. */
    public static int shade(Entity entity, float partialTick, int light) {
        FoliageSearch foliage = new FoliageSearch(entity.level());
        Vec3 at = entity.getPosition(partialTick);
        float cover = coverOf(foliage, entity.getBoundingBox().move(at.subtract(entity.position())));
        if (cover == 0.0F) {
            return light;
        }
        return shade(light, cover, foliage.depthOf(at.add(0.0, entity.getBbHeight() * 0.5, 0.0)));
    }

    /**
     * @param light the packed light of the sky and of the blocks
     * @param cover how much of the body is in leaves, from 0 to 1
     * @param depth how far its middle is from open air, in blocks
     */
    static int shade(int light, float cover, float depth) {
        float left = Mth.lerp(cover, 1.0F, Mth.lerp(Math.min(1.0F, depth / DARK_DEPTH), EDGE_LIGHT, HEART_LIGHT));
        return (int) ((light & 0xFFFF) * left) | (int) ((light >>> 16) * left) << 16;
    }

    /** How much of a body is in leaves, from 0 to 1. */
    static float coverOf(FoliageSearch foliage, AABB box) {
        if (Math.max(box.getYsize(), Math.max(box.getXsize(), box.getZsize())) > GIANT) {
            return 0.0F;
        }
        double covered = 0.0;
        for (BlockPos pos : BlockPos.betweenClosed(box)) {
            if (foliage.isLeaves(pos)) {
                AABB common = box.intersect(new AABB(pos));
                covered += common.getXsize() * common.getYsize() * common.getZsize();
            }
        }
        double volume = box.getXsize() * box.getYsize() * box.getZsize();
        return volume <= 0.0 ? 0.0F : (float) Math.min(1.0, covered / volume);
    }
}
