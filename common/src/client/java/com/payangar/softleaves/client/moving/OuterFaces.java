package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.inside.EyesInFoliage;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;

/**
 * The faces where the foliage around the eyes ends, seen from within: the game draws them from outside only,
 * and the last block before open air looked missing. Drawn over the mesh, which shows nothing there.
 */
final class OuterFaces {
    /** They appear between these distances from the eyes, in blocks. */
    static final float GONE_FROM = 4.5F;

    static final float WHOLE_WITHIN = 3.0F;

    /** Blocks are looked for once a tick, this much farther, in blocks: the eyes move in between. */
    private static final double SLACK = 1.0;

    private record Block(Set<Direction> sides, LeavesQuads quads) {}

    interface Drawing {
        /** @param shown from 0 to 1, how much of the faces of this block show */
        void draw(LeavesQuads quads, BlockPos pos, float shown);
    }

    private final Long2ObjectOpenHashMap<Set<Direction>> sides = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Block> baked = new Long2ObjectOpenHashMap<>();

    void clear() {
        sides.clear();
        baked.clear();
    }

    /** Looks for the blocks with such faces around the eyes. */
    void find(FoliageSearch foliage, Vec3 eyes, LongPredicate excluded) {
        sides.clear();
        if (foliage.distanceTo(eyes, SLACK) < SLACK) {
            LongSet around = new LongOpenHashSet();
            foliage.collect(eyes, 0.0, GONE_FROM + SLACK, around);
            for (long pos : around) {
                Set<Direction> open = foliage.openSides(BlockPos.of(pos));
                if (!open.isEmpty() && !excluded.test(pos)) {
                    sides.put(pos, open);
                }
            }
        }
        baked.keySet().retainAll(sides.keySet());
    }

    /** A mesh is built again when a block, the light or the biome changes: the faces follow it. */
    void refresh(long section) {
        baked.keySet().removeIf(pos -> SectionPos.blockToSection(pos) == section);
    }

    /** @param bake all the faces of a block, null once it is no longer leaves */
    void forEach(
            FoliageSearch foliage, EyesInFoliage eyes, Vec3 camera, LongFunction<LeavesQuads> bake, Drawing drawing) {
        if (eyes.framed() <= 0.0F) {
            return;
        }
        for (var entry : sides.long2ObjectEntrySet()) {
            long packed = entry.getLongKey();
            BlockPos pos = BlockPos.of(packed);
            if (FoliageSearch.squaredDistance(pos, camera) >= GONE_FROM * GONE_FROM) {
                continue;
            }
            float shown = eyes.framed() * EyesInFoliage.sameFoliage(foliage, pos, camera);
            if (shown <= 0.0F) {
                continue;
            }
            Block block = baked.get(packed);
            if (block == null || !block.sides.equals(entry.getValue())) {
                LeavesQuads all = bake.apply(packed);
                if (all == null) {
                    continue;
                }
                block = new Block(entry.getValue(), all.fromWithin(entry.getValue()));
                baked.put(packed, block);
            }
            drawing.draw(block.quads, pos, shown);
        }
    }
}
