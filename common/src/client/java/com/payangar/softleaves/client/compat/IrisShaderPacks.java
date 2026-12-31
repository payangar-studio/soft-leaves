package com.payangar.softleaves.client.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.payangar.softleaves.client.moving.ShaderPacks;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The shader packs of Iris. Loaded only when Iris is there. Its API does not tell how a pack wants the
 * vertices of a block: this alone comes from the inside of Iris, read without changing it.
 */
public final class IrisShaderPacks implements ShaderPacks {
    public static final String MOD_ID = "iris";

    /** What Iris gives to a block that the pack does not name. */
    private static final int UNNAMED = -1;

    private static final byte NOT_A_FLUID = 0;

    @Override
    public boolean inUse() {
        return IrisApi.getInstance().isShaderPackInUse();
    }

    @Override
    public boolean separatesOcclusion() {
        return WorldRenderingSettings.INSTANCE.shouldUseSeparateAo();
    }

    @Override
    public void beginBlock(VertexConsumer builder, BlockState state, BlockPos pos) {
        Object2IntMap<BlockState> ids = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        if (ids != null && builder instanceof BlockSensitiveBufferBuilder sensitive) {
            byte emission = (byte) state.getLightEmission();
            sensitive.beginBlock(
                    ids.getOrDefault(state, UNNAMED), NOT_A_FLUID, emission, pos.getX(), pos.getY(), pos.getZ());
        }
    }

    @Override
    public void endBlock(VertexConsumer builder) {
        if (builder instanceof BlockSensitiveBufferBuilder sensitive) {
            sensitive.endBlock();
        }
    }

    @Override
    public void onShadows(Shadows shadows) {
        IrisApi.getInstance()
                .registerShadowRenderCallback(
                        (modelView, projection, x, y, z, partialTick) -> shadows.draw(new Vec3(x, y, z)));
    }
}
