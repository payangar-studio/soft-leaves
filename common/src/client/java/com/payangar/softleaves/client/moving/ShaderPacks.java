package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What draws the world with the shaders of a pack, when the player has a mod for it. */
public interface ShaderPacks {
    ShaderPacks NONE = new ShaderPacks() {
        @Override
        public boolean inUse() {
            return false;
        }

        @Override
        public boolean separatesOcclusion() {
            return false;
        }

        @Override
        public void beginBlock(VertexConsumer builder, BlockState state, BlockPos pos) {}

        @Override
        public void endBlock(VertexConsumer builder) {}

        @Override
        public void onShadows(Shadows shadows) {}
    };

    /** Draws what casts a shadow. */
    @FunctionalInterface
    interface Shadows {
        /** @param camera the point the vertices are relative to */
        void draw(Vec3 camera);
    }

    /** Whether a pack draws the world now: only the pipelines it knows are drawn. */
    boolean inUse();

    /** Whether the pack reads the ambient occlusion in the alpha of a vertex, and not in its colour. */
    boolean separatesOcclusion();

    /**
     * Tells which block the next vertices are, for the pack to give it its material and its wind.
     *
     * @param pos of the block, in the space of the vertices
     */
    void beginBlock(VertexConsumer builder, BlockState state, BlockPos pos);

    void endBlock(VertexConsumer builder);

    /** Calls {@code shadows} each time a pack draws them. */
    void onShadows(Shadows shadows);
}
