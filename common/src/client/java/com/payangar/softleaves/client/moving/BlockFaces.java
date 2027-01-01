package com.payangar.softleaves.client.moving;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Gives the faces of a block tinted and shaded as in the mesh. The renderers of the meshes do not all
 * shade alike: a loader whose one can be replaced gives its own.
 */
@FunctionalInterface
public interface BlockFaces {
    /** Receives the corners of the faces, four by four, in the block's space. */
    interface Corners {
        void add(float x, float y, float z, float u, float v, int color, int light);
    }

    /** @param occlusion whether the colours hold the ambient occlusion */
    void collect(
            ClientLevel level,
            BlockPos pos,
            BlockState state,
            BlockStateModel model,
            boolean occlusion,
            Corners corners);

    /** Those of vanilla's meshes. */
    static void vanilla(
            ClientLevel level,
            BlockPos pos,
            BlockState state,
            BlockStateModel model,
            boolean occlusion,
            Corners corners) {
        Minecraft minecraft = Minecraft.getInstance();
        new ModelBlockRenderer(occlusion, true, minecraft.getBlockColors())
                .tesselateBlock(
                        (x, y, z, quad, shading) -> {
                            for (int i = 0; i < 4; i++) {
                                corners.add(
                                        x + quad.position(i).x(),
                                        y + quad.position(i).y(),
                                        z + quad.position(i).z(),
                                        UVPair.unpackU(quad.packedUV(i)),
                                        UVPair.unpackV(quad.packedUV(i)),
                                        ARGB.scaleRGB(shading.getColor(), shading.getBrightness(i)),
                                        shading.getLightCoordsWithEmission(i, quad.materialInfo().lightEmission()));
                            }
                        },
                        0.0F,
                        0.0F,
                        0.0F,
                        level,
                        pos,
                        state,
                        model,
                        state.getSeed(pos));
    }
}
