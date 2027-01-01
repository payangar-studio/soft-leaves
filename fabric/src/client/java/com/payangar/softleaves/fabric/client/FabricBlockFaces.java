package com.payangar.softleaves.fabric.client;

import com.payangar.softleaves.client.moving.BlockFaces;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The faces of a block from the renderer that builds the meshes: Fabric's, or the one of a mod like Sodium. */
final class FabricBlockFaces {
    private FabricBlockFaces() {}

    /** A {@link BlockFaces}. */
    static void collect(
            ClientLevel level,
            BlockPos pos,
            BlockState state,
            BlockStateModel model,
            boolean occlusion,
            BlockFaces.Corners corners) {
        Minecraft minecraft = Minecraft.getInstance();
        Renderer renderer = Renderer.get();
        renderer.altModelBlockRenderer(
                        occlusion, true, minecraft.getBlockColors())
                .tesselateBlock(
                        renderer.quadEmitter(quad -> {
                            for (int i = 0; i < 4; i++) {
                                corners.add(
                                        quad.x(i),
                                        quad.y(i),
                                        quad.z(i),
                                        quad.u(i),
                                        quad.v(i),
                                        quad.color(i),
                                        quad.lightmap(i));
                            }
                        }),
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
