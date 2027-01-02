package com.payangar.softleaves.fabric.client;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.compat.ImmersiveVfxEffects;
import com.payangar.softleaves.client.compat.ImmersiveVfxFaces;
import com.payangar.softleaves.client.compat.IrisShaderPacks;
import com.payangar.softleaves.client.compat.SodiumBlockFaces;
import com.payangar.softleaves.client.inside.EyesInFoliage;
import com.payangar.softleaves.client.inside.LeafScreen;
import com.payangar.softleaves.client.moving.BlockFaces;
import com.payangar.softleaves.client.moving.FoliagePipeline;
import com.payangar.softleaves.client.moving.MovingLeaves;
import com.payangar.softleaves.client.moving.ThinnedLeaves;
import com.payangar.softleaves.client.particle.TornLeafParticle;
import com.payangar.softleaves.foliage.TornLeaf;
import com.payangar.softleaves.vendor.network.FabricNetworkClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.SpriteSourceRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.LeavesBlock;

/** Fabric's client entrypoint, named in the generated fabric.mod.json. */
public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricNetworkClient.register(CommonEntrypoint.NETWORK);
        ParticleProviderRegistry.getInstance().register(TornLeaf.TYPE, TornLeafParticle::create);
        registerMovingLeaves();
        registerInsideView();
        ClientEntrypoint.init();
    }

    private static void registerMovingLeaves() {
        FoliagePipeline pipeline = new FoliagePipeline(RenderPipelines.BLOCK_SNIPPET, RenderType::create);
        pipeline.pipelines().forEach(RenderPipelines::register);
        BlockFaces faces = FabricBlockFaces::collect;
        if (FabricLoader.getInstance().isModLoaded(SodiumBlockFaces.MOD_ID)) {
            faces = new SodiumBlockFaces(faces);
        }
        if (FabricLoader.getInstance().isModLoaded(ImmersiveVfxEffects.MOD_ID)) {
            MovingLeaves.INSTANCE.setTerrainEffects(new ImmersiveVfxEffects());
            faces = new ImmersiveVfxFaces(faces);
        }
        MovingLeaves.INSTANCE.setDrawing(pipeline, faces);
        boolean iris = FabricLoader.getInstance().isModLoaded(IrisShaderPacks.MOD_ID);
        if (iris) {
            MovingLeaves.INSTANCE.setShaderPacks(new IrisShaderPacks());
        }
        SpriteSourceRegistry.register(ThinnedLeaves.ID, new ThinnedLeaves(iris).codec());
        ModelLoadingPlugin.register(context -> context.modifyBlockModelAfterBake()
                .register((model, block) ->
                        block.state().getBlock() instanceof LeavesBlock ? new FabricLeavesModel(model) : model));
        ClientTickEvents.END_CLIENT_TICK.register(MovingLeaves.INSTANCE::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context ->
                MovingLeaves.INSTANCE.submit(context.submitNodeCollector(), context.poseStack()));
    }

    private static void registerInsideView() {
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.MISC_OVERLAYS,
                LeafScreen.ID,
                (graphics, frame) -> LeafScreen.INSTANCE.draw(graphics));
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) ->
                !EyesInFoliage.INSTANCE.hidesOutline(Minecraft.getInstance().level.getBlockState(outline.pos())));
    }
}
