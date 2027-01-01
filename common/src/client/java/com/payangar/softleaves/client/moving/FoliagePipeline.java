package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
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
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.BlockRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureResources;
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

    private static final int TEXELS = 4;
    private static final int LINE_BYTES = TEXELS * 4 * Float.BYTES;

    /** The shader gives each place in the world its own offset, over this many blocks. */
    private static final double PLACES = 64.0;

    private final RenderPipeline cutoutPipeline;
    private final RenderPipeline solidPipeline;
    private final BiFunction<String, RenderSetup, RenderType> renderTypes;
    private RenderType cutout;
    private RenderType solid;
    private RenderType packCutout;
    private RenderType packSolid;
    private TextureResources texture;
    private Vector3f packOrigin = new Vector3f();
    private GpuSampler copiedSampler;
    /** Read by the client gametests too. */
    GpuSampler blockSampler;

    /**
     * @param renderTypes {@code RenderType.create}, which vanilla keeps private and both loaders open
     */
    public FoliagePipeline(BiFunction<String, RenderSetup, RenderType> renderTypes) {
        cutoutPipeline = pipeline("moving_foliage_cutout")
                .withShaderDefine("ALPHA_CUTOUT", 0.5F)
                .build();
        solidPipeline = pipeline("moving_foliage_solid").build();
        this.renderTypes = renderTypes;
    }

    /** For each loader to have a resource reload build them. */
    public List<RenderPipeline> pipelines() {
        return List.of(cutoutPipeline, solidPipeline);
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

    /** As {@code RenderPipelines.block}, with the springs. */
    private static RenderPipeline.Builder pipeline(String name) {
        return RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
                .withBindGroupLayout(BindGroupLayout.builder()
                        .withUniform(SPRINGS, UniformType.COMBINED_IMAGE_SAMPLER)
                        .build())
                .withLocation(id("pipeline/" + name))
                .withVertexShader(id("core/foliage"))
                .withFragmentShader(id("core/foliage"))
                .withVertexBinding(0, DefaultVertexFormat.BLOCK)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withDepthStencilState(DepthStencilState.DEFAULT);
    }

    private RenderSetup.RenderSetupBuilder setup(RenderPipeline pipeline) {
        return RenderSetup.nonOitBuilder(pipeline)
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
                "moving_foliage_pack_cutout", packSetup(vanilla(BlockRenderPipelineVariant.CUTOUT)));
        packSolid = renderTypes.apply(
                "moving_foliage_pack_solid", packSetup(vanilla(BlockRenderPipelineVariant.SOLID)));
    }

    private static RenderPipeline vanilla(BlockRenderPipelineVariant variant) {
        return RenderPipelines.block(new RenderPipelines.BlockParameters(variant, null));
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
            texture = springsTexture();
            Minecraft.getInstance()
                    .getTextureManager()
                    .registerProvider(SPRINGS_TEXTURE, new ExternalTextureProvider(texture));
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(LINES * LINE_BYTES);
            boolean thirdPerson = body != null;
            Vec3 sight = thirdPerson ? body.subtract(camera) : Vec3.ZERO;
            data.putFloat(field.springs().size());
            data.putFloat(eyes.glow()).putFloat(eyes.heap()).putFloat(thirdPerson ? 1.0F : 0.0F);
            data.putFloat(place(camera.x)).putFloat(place(camera.y)).putFloat(place(camera.z)).putFloat(0.0F);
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
                    .writeToTexture(texture.texture(), data, 0, 0, 0, 0, TEXELS, LINES);
        }
    }

    private static float place(double coordinate) {
        return (float) Mth.positiveModulo(coordinate, PLACES);
    }

    private static TextureResources springsTexture() {
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        GpuTexture springs = RenderSystem.getDevice()
                .createTexture("Soft Leaves springs", usage, GpuFormat.RGBA32_FLOAT, TEXELS, LINES, 1, 1);
        return new TextureResources(
                springs,
                RenderSystem.getDevice().createTextureView(springs),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
    }
}
