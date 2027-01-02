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
import com.payangar.softleaves.client.inside.EyesInFoliage;
import com.payangar.softleaves.mixin.client.LevelRendererAccessor;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

/**
 * Draws blocks as the terrain does, with shaders that move them by the springs, and open them around the
 * eyes and before the body. All of it goes to the shaders as a texture, all a render type can carry.
 */
public final class FoliagePipeline {
    /** The name the shader gives to the texture. */
    private static final String SPRINGS = "Springs";

    private static final Identifier SPRINGS_TEXTURE = id("dynamic/springs");

    /** A first line holds their number and the view, then each spring has its own. */
    private static final int LINES = 1 + FoliageField.MAX_SPRINGS;

    private static final int TEXELS = 3;
    private static final int LINE_BYTES = TEXELS * 4 * Float.BYTES;

    private final RenderPipeline.Snippet block;
    private RenderPipeline cutoutPipeline;
    private RenderPipeline solidPipeline;
    private final BiFunction<String, RenderSetup, RenderType> renderTypes;
    private RenderType cutout;
    private RenderType solid;
    private RenderType packCutout;
    private RenderType packSolid;
    private SpringsTexture texture;
    private Vector3f packOrigin = new Vector3f();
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
        this.block = block;
        this.renderTypes = renderTypes;
        renew();
    }

    /** Draws with new pipelines, the same as before, which no other mod has replaced yet. */
    public void renew() {
        cutoutPipeline = builder(false).build();
        solidPipeline = builder(true).build();
        // Made again with them.
        cutout = null;
    }

    /** To register, for a resource reload to build them. */
    public List<RenderPipeline> pipelines() {
        return List.of(cutoutPipeline, solidPipeline);
    }

    public RenderPipeline pipeline(boolean opaque) {
        return opaque ? solidPipeline : cutoutPipeline;
    }

    RenderType renderType(boolean opaque) {
        return opaque ? solid : cutout;
    }

    /** Those a shader pack draws with its program of the terrain. */
    RenderType packRenderType(boolean opaque) {
        return opaque ? packSolid : packCutout;
    }

    /**
     * Places what a shader pack draws. Its vertices start from the corner of the block of the camera, not
     * from the camera: a pack is told the middle of each block from there, in whole blocks.
     */
    void placePack(Vec3 camera) {
        packOrigin = withinBlock(camera);
    }

    /** Where a point is in its block. */
    static Vector3f withinBlock(Vec3 at) {
        return new Vector3f((float) Mth.frac(at.x), (float) Mth.frac(at.y), (float) Mth.frac(at.z));
    }

    private RenderSetup packSetup(RenderPipeline pipeline) {
        return setup(pipeline)
                .setLayeringTransform(new LayeringTransform(
                        "soft_leaves_pack", view -> view.translate(-packOrigin.x, -packOrigin.y, -packOrigin.z)))
                .createRenderSetup();
    }

    /** What {@link #pipeline} is built from, for a variant with other shaders. */
    public RenderPipeline.Builder builder(boolean opaque) {
        RenderPipeline.Builder builder = RenderPipeline.builder(block)
                .withBindGroupLayout(BindGroupLayout.builder()
                        .withUniform(SPRINGS, UniformType.COMBINED_IMAGE_SAMPLER)
                        .build())
                .withLocation(id("pipeline/moving_foliage_" + (opaque ? "solid" : "cutout")))
                .withVertexShader(id("core/foliage"))
                .withFragmentShader(id("core/foliage"))
                .withColorTargetState(ColorTargetState.DEFAULT);
        return opaque ? builder : builder.withShaderDefine("ALPHA_CUTOUT", 0.5F);
    }

    private RenderSetup.RenderSetupBuilder setup(RenderPipeline pipeline) {
        return RenderSetup.builder(pipeline)
                .useLightmap()
                .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS, () -> blockSampler);
    }

    private RenderSetup springsSetup(RenderPipeline pipeline) {
        return setup(pipeline).withTexture(SPRINGS, SPRINGS_TEXTURE).createRenderSetup();
    }

    /**
     * Samples the atlas as the terrain does, for a leaf to look the same once out of the mesh. A copy:
     * the terrain's own may be closed before this frame is drawn, once an option has changed. A render
     * type keeps the first sampler it is given: a new one takes new render types.
     */
    void followTerrainSampler() {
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
        cutout = renderTypes.apply("moving_foliage_cutout", springsSetup(cutoutPipeline));
        solid = renderTypes.apply("moving_foliage_solid", springsSetup(solidPipeline));
        packCutout = renderTypes.apply(
                "moving_foliage_pack_cutout", packSetup(RenderPipelines.CUTOUT_BLOCK));
        packSolid = renderTypes.apply(
                "moving_foliage_pack_solid", packSetup(RenderPipelines.SOLID_BLOCK));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, path);
    }

    /**
     * Before the blocks are submitted, each frame.
     *
     * @param body the one to keep in sight in third person, null in first person
     */
    void prepare(FoliageField field, EyesInFoliage eyes, Vec3 camera, @Nullable Vec3 body) {
        followTerrainSampler();
        upload(field, eyes, camera, body);
    }

    /** Sends the springs and the view to the shaders, relative to the camera like the vertices. */
    private void upload(FoliageField field, EyesInFoliage eyes, Vec3 camera, @Nullable Vec3 body) {
        if (texture == null) {
            texture = new SpringsTexture();
            Minecraft.getInstance().getTextureManager().register(SPRINGS_TEXTURE, texture);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(LINES * LINE_BYTES);
            boolean thirdPerson = body != null;
            Vec3 sight = thirdPerson ? body.subtract(camera) : Vec3.ZERO;
            data.putFloat(field.springs().size());
            data.putFloat(eyes.glow()).putFloat(thirdPerson ? 1.0F : 0.0F).putFloat(0.0F);
            data.putFloat((float) sight.x).putFloat((float) sight.y).putFloat((float) sight.z).putFloat(0.0F);
            data.putFloat(eyes.goneWithin(thirdPerson)).putFloat(eyes.wholeFrom(thirdPerson));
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
