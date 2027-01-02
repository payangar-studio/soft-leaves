package com.payangar.softleaves.client.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.moving.FoliagePipeline;
import com.payangar.softleaves.client.moving.TerrainEffects;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The shadows, the lights and the sway that ImmersiveVFX gives to the terrain. While some are on, it replaces the
 * pipelines of the game by its own, which it makes once and keeps. It does not know those of the foliage: here,
 * they are given one to keep for them, with the shaders {@code core/foliage_immersivevfx}. ImmersiveVFX then
 * draws with it whenever it does so for the terrain, and only then.
 *
 * <p>It has no API for that: all that is known of its inside is here and in these shaders. When it is not as
 * expected, the foliage is drawn as without it.
 */
public final class ImmersiveVfxEffects implements TerrainEffects {
    public static final String MOD_ID = "immersivevfx";

    private static final Logger LOGGER = LoggerFactory.getLogger(CommonEntrypoint.MOD_ID);

    private static final String CLIENT = "com.shinyflvres.immersivevfx.client.";

    private static final Identifier SHADERS = id("core/foliage_immersivevfx");

    private static final Identifier SHADOW_SHADER = id("core/foliage_immersivevfx_shadow");

    /**
     * What draws the foliage in place of a pipeline.
     *
     * @param effects one of the sets of effects that ImmersiveVFX enumerates
     */
    private record Variant(Object effects, RenderPipeline plain, RenderPipeline pipeline) {}

    /** Any pipeline of the game, as last built: another one tells that the shaders were built again. */
    private @Nullable CompiledRenderPipeline built;

    private List<Variant> variants = List.of();

    /** Whether ImmersiveVFX draws the foliage with the variants. */
    private boolean given;

    private boolean unknown;

    @Override
    public void giveTo(FoliagePipeline foliage) {
        CompiledRenderPipeline now = RenderSystem.getCompiledPipelineNullable(RenderPipelines.CUTOUT_TERRAIN);
        if (unknown || now == built) {
            return;
        }
        boolean first = built == null;
        built = now;
        if (given && build()) {
            return;
        }
        try {
            // ImmersiveVFX keeps what it drew a pipeline with: only new ones take, or lose, the variants.
            if (!first) {
                foliage.renew();
            }
            if (!given) {
                variants = variants(foliage);
            }
            given = !given && build();
            if (given) {
                Map<Object, Map<RenderPipeline, RenderPipeline>> kept = keptPipelines();
                for (Variant variant : variants) {
                    kept.computeIfAbsent(variant.effects, effects -> new IdentityHashMap<>())
                            .put(variant.plain, variant.pipeline);
                }
            } else {
                LOGGER.warn("Moving leaves go without the effects of ImmersiveVFX: their shaders do not fit together");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            unknown = true;
            LOGGER.warn("Moving leaves go without the effects of this version of ImmersiveVFX", e);
        }
    }

    /** Builds them all: one that cannot be would stop the game once drawn. */
    private boolean build() {
        return variants.stream().allMatch(each -> RenderSystem.getCompiledPipelineNullable(each.pipeline) != null);
    }

    /** By set of effects, the pipelines it has made so far, each by the one it takes the place of. */
    @SuppressWarnings("unchecked")
    private static Map<Object, Map<RenderPipeline, RenderPipeline>> keptPipelines()
            throws ReflectiveOperationException {
        Field shared = Class.forName(CLIENT + "VfxShadows").getDeclaredField("SHARED");
        shared.setAccessible(true);
        return (Map<Object, Map<RenderPipeline, RenderPipeline>>) shared.get(null);
    }

    private static List<Variant> variants(FoliagePipeline foliage) throws ReflectiveOperationException {
        Class<?> allEffects = Class.forName(CLIENT + "VfxShadows$TerrainVariant");
        Method modify = Class.forName(CLIENT + "VfxShadows")
                .getMethod("modify", RenderPipeline.class, Identifier.class, allEffects);
        // For what casts a shadow without being in a mesh.
        Object shadow = allEffects.getField("FEATURE_CASTER").get(null);
        boolean sodium = (boolean)
                Class.forName(CLIENT + "RendererCompat").getMethod("sodiumPresent").invoke(null);
        List<Variant> variants = new ArrayList<>();
        for (boolean opaque : new boolean[] {false, true}) {
            RenderPipeline plain = foliage.pipeline(opaque);
            RenderPipeline terrain = opaque ? RenderPipelines.SOLID_TERRAIN : RenderPipelines.CUTOUT_TERRAIN;
            for (Object effects : allEffects.getEnumConstants()) {
                Identifier name = plain.getLocation()
                        .withSuffix("_immersivevfx_" + effects.toString().toLowerCase(Locale.ROOT));
                RenderPipeline.Builder builder = foliage.builder(opaque).withLocation(name);
                RenderPipeline modified = (RenderPipeline) modify.invoke(null, terrain, name, effects);
                if (effects == shadow) {
                    // It draws both sides of the terrain that has holes, except with Sodium.
                    builder.withFragmentShader(SHADOW_SHADER).withCull(opaque || sodium);
                } else if (modified != terrain) {
                    giveChanges(terrain, modified, builder);
                } else {
                    continue;
                }
                variants.add(new Variant(effects, plain, builder.build()));
            }
        }
        return variants;
    }

    /** What changes in a pipeline of the terrain: which effects its shaders show, and what they read for that. */
    private static void giveChanges(RenderPipeline terrain, RenderPipeline modified, RenderPipeline.Builder foliage) {
        foliage.withVertexShader(SHADERS).withFragmentShader(SHADERS);
        modified.getShaderDefines().flags().stream()
                .filter(flag -> !terrain.getShaderDefines().flags().contains(flag))
                .forEach(foliage::withShaderDefine);
        modified.getBindGroupLayouts().stream()
                .filter(layout -> !terrain.getBindGroupLayouts().contains(layout))
                .forEach(foliage::withBindGroupLayout);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, path);
    }
}
