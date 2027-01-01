package com.payangar.softleaves.client.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.payangar.softleaves.client.moving.ShaderPacks;
import com.payangar.softleaves.mixin.client.BufferBuilderAccessor;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder;
import net.irisshaders.iris.vertices.IrisVertexFormats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

/**
 * The shader packs of Iris. Loaded only when Iris is there. Its API does not tell how a pack wants the
 * vertices of a block: this alone comes from the inside of Iris, read without changing it.
 */
public final class IrisShaderPacks implements ShaderPacks {
    public static final String MOD_ID = "iris";

    /** What Iris gives to a block that the pack does not name. */
    private static final int UNNAMED = -1;

    private static final byte NOT_A_FLUID = 0;

    /** Where the light a block gives is, after its middle. */
    private static final int LIGHT = 3;

    private byte light;
    private int firstVertex;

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
            light = (byte) state.getLightEmission();
            firstVertex = ((BufferBuilderAccessor) builder).softleaves$getVertices();
            sensitive.beginBlock(
                    ids.getOrDefault(state, UNNAMED), NOT_A_FLUID, light, pos.getX(), pos.getY(), pos.getZ());
        }
    }

    @Override
    public void endBlock(VertexConsumer builder) {
        if (builder instanceof BlockSensitiveBufferBuilder sensitive) {
            sensitive.endBlock();
            writeLight((BufferBuilderAccessor) builder);
        }
    }

    /** Before 26.2, Iris writes -1 whatever light it is told, where its terrain has the right one. */
    private void writeLight(BufferBuilderAccessor builder) {
        VertexFormat format = builder.softleaves$getFormat();
        if (!format.contains(IrisVertexFormats.MID_BLOCK_ELEMENT)) {
            return;
        }
        long at = builder.softleaves$getVertexPointer() + format.getOffset(IrisVertexFormats.MID_BLOCK_ELEMENT) + LIGHT;
        for (int i = builder.softleaves$getVertices(); i > firstVertex; i--) {
            MemoryUtil.memPutByte(at, light);
            at -= format.getVertexSize();
        }
    }

    @Override
    public void onShadows(Shadows shadows) {
        IrisApi.getInstance()
                .registerShadowRenderCallback(
                        (modelView, projection, x, y, z, partialTick) -> shadows.draw(new Vec3(x, y, z)));
    }
}
