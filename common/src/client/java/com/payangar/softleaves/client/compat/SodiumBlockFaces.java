package com.payangar.softleaves.client.compat;

import com.payangar.softleaves.client.moving.BlockFaces;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The faces of the leaves in the meshes of Sodium: where biomes meet, it blends the colour of some leaves
 * from corner to corner, but not in the blocks drawn apart from a mesh.
 *
 * @param flat the faces, of one colour each block
 */
public record SodiumBlockFaces(BlockFaces flat) implements BlockFaces {
    public static final String MOD_ID = "sodium";

    @Override
    public void collect(
            ClientLevel level,
            BlockPos pos,
            BlockState state,
            BlockStateModel model,
            boolean occlusion,
            Corners corners) {
        if (!isBlended(state.getBlock())
                || Minecraft.getInstance().options.biomeBlendRadius().get() == 0) {
            flat.collect(level, pos, state, model, occlusion, corners);
            return;
        }
        int tint = BiomeColors.getAverageFoliageColor(level, pos);
        flat.collect(level, pos, state, model, occlusion, (x, y, z, u, v, color, light) -> {
            int blended = blendedTint(level, Vec3.atLowerCornerOf(pos).add(x - 0.5, y - 0.5, z - 0.5));
            corners.add(x, y, z, u, v, retint(color, tint, blended), light);
        });
    }

    /** Those Sodium gives its blended colour to. */
    private static boolean isBlended(Block block) {
        return block == Blocks.OAK_LEAVES
                || block == Blocks.JUNGLE_LEAVES
                || block == Blocks.ACACIA_LEAVES
                || block == Blocks.DARK_OAK_LEAVES
                || block == Blocks.MANGROVE_LEAVES;
    }

    /** Between the four blocks around a point. */
    private static int blendedTint(ClientLevel level, Vec3 point) {
        BlockPos from = BlockPos.containing(point);
        float east = (float) (point.x - from.getX());
        float south = (float) (point.z - from.getZ());
        int north = ARGB.linearLerp(
                east,
                BiomeColors.getAverageFoliageColor(level, from),
                BiomeColors.getAverageFoliageColor(level, from.east()));
        int beyond = ARGB.linearLerp(
                east,
                BiomeColors.getAverageFoliageColor(level, from.south()),
                BiomeColors.getAverageFoliageColor(level, from.south().east()));
        return ARGB.linearLerp(south, north, beyond);
    }

    private static int retint(int color, int from, int to) {
        return ARGB.color(
                ARGB.alpha(color),
                retintChannel(ARGB.red(color), ARGB.red(from), ARGB.red(to)),
                retintChannel(ARGB.green(color), ARGB.green(from), ARGB.green(to)),
                retintChannel(ARGB.blue(color), ARGB.blue(from), ARGB.blue(to)));
    }

    private static int retintChannel(int shaded, int from, int to) {
        return from == 0 ? shaded : Mth.clamp(Math.round((float) shaded * to / from), 0, 255);
    }
}
