package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.mixin.client.LevelRendererAccessor;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryStack;

/**
 * Draws blocks as the terrain does, with a vertex shader that moves them by the springs. The springs go to
 * the shader as a texture, all a render type can carry.
 */
public final class FoliagePipeline {
    /** The name the shader gives to the texture. */
    private static final String SPRINGS = "Springs";

    private static final Identifier SPRINGS_TEXTURE = id("dynamic/springs");

    /** A first line holds their number, then each spring has its own. */
    private static final int LINES = 1 + FoliageField.MAX_SPRINGS;

    private static final int TEXELS = 4;
    private static final int LINE_BYTES = TEXELS * 4 * Float.BYTES;

    private final RenderPipeline cutoutPipeline;
    private final RenderPipeline solidPipeline;
    private final BiFunction<String, RenderSetup, RenderType> renderTypes;
    private RenderType cutout;
    private RenderType solid;
    private SpringsTexture texture;
    private GpuSampler copiedSampler;
    /** Read by the client gametests too. */
    GpuSampler blockSampler;

    /**
     * Takes what vanilla keeps private and both loaders open.
     *
     * @param block {@code RenderPipelines.BLOCK_SNIPPET}
     * @param renderTypes {@code RenderType.create}
     */
    public FoliagePipeline(RenderPipeline.Snippet block, BiFunction<String, RenderSetup, RenderType> renderTypes) {
        cutoutPipeline = pipeline(block, "moving_foliage_cutout")
                .withShaderDefine("ALPHA_CUTOUT", 0.5F)
                .build();
        solidPipeline = pipeline(block, "moving_foliage_solid").build();
        this.renderTypes = renderTypes;
    }

    /** To register, for a resource reload to build them. */
    public List<RenderPipeline> pipelines() {
        return List.of(cutoutPipeline, solidPipeline);
    }

    RenderType renderType(boolean opaque) {
        return opaque ? solid : cutout;
    }

    private static RenderPipeline.Builder pipeline(RenderPipeline.Snippet block, String name) {
        return RenderPipeline.builder(block)
                .withBindGroupLayout(BindGroupLayout.builder()
                        .withUniform(SPRINGS, UniformType.COMBINED_IMAGE_SAMPLER)
                        .build())
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id("core/foliage"))
                .withFragmentShader(id("core/foliage"))
                .withColorTargetState(ColorTargetState.DEFAULT);
    }

    private RenderSetup setup(RenderPipeline pipeline) {
        return RenderSetup.builder(pipeline)
                .useLightmap()
                .withTexture(SPRINGS, SPRINGS_TEXTURE)
                .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, () -> blockSampler)
                .createRenderSetup();
    }

    /**
     * Samples the atlas as the terrain does, for a leaf to look the same once out of the mesh. A copy:
     * the terrain's own may be closed before this frame is drawn, once an option has changed. A render
     * type keeps the first sampler it is given: a new one takes new render types.
     */
    private void followTerrainSampler() {
        GpuSampler terrain =
                ((LevelRendererAccessor) Minecraft.getInstance().levelRenderer).softleaves$getChunkLayerSampler();
        if (cutout != null && (terrain == null || terrain == copiedSampler)) {
            return;
        }
        if (blockSampler != null) {
            blockSampler.close();
            blockSampler = null;
        }
        copiedSampler = terrain;
        if (terrain != null) {
            blockSampler = RenderSystem.getDevice()
                    .createSampler(
                            terrain.getAddressModeU(),
                            terrain.getAddressModeV(),
                            terrain.getMinFilter(),
                            terrain.getMagFilter(),
                            terrain.getMaxAnisotropy(),
                            terrain.getMaxLod());
        }
        cutout = renderTypes.apply("moving_foliage_cutout", setup(cutoutPipeline));
        solid = renderTypes.apply("moving_foliage_solid", setup(solidPipeline));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, path);
    }

    /** Before the blocks are submitted, each frame. */
    void prepare(FoliageField field, Vec3 camera) {
        followTerrainSampler();
        upload(field, camera);
    }

    /** Sends the springs to the shader, relative to the camera like the vertices. */
    private void upload(FoliageField field, Vec3 camera) {
        if (texture == null) {
            texture = new SpringsTexture();
            Minecraft.getInstance().getTextureManager().register(SPRINGS_TEXTURE, texture);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(LINES * LINE_BYTES);
            data.putFloat(0, field.springs().size());
            int line = LINE_BYTES;
            for (FoliageField.Spring spring : field.springs()) {
                Vec3 at = spring.at.subtract(camera);
                data.position(line);
                data.putFloat((float) at.x).putFloat((float) at.y).putFloat((float) at.z).putFloat(spring.height);
                data.putFloat(spring.lean.x).putFloat(spring.lean.y).putFloat(spring.lean.z).putFloat(spring.open);
                data.putFloat(spring.radius);
                line += LINE_BYTES;
            }
            data.rewind();
            RenderSystem.getDevice()
                    .createCommandEncoder()
                    .writeToTexture(texture.getTexture(), data, 0, 0, 0, 0, TEXELS, LINES);
        }
    }

    private static final class SpringsTexture extends AbstractTexture {
        SpringsTexture() {
            int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
            texture = RenderSystem.getDevice()
                    .createTexture("Soft Leaves springs", usage, GpuFormat.RGBA32_FLOAT, TEXELS, LINES, 1, 1);
            textureView = RenderSystem.getDevice().createTextureView(texture);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }
}
