package com.payangar.softleaves.neoforge.client;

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
import com.payangar.softleaves.vendor.neoforge.NeoForgeConfigScreen;
import com.payangar.softleaves.vendor.network.client.NeoForgeNetworkClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge's client entrypoint, never loaded on a dedicated server. */
@Mod(value = CommonEntrypoint.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntrypoint {
    public NeoForgeClientEntrypoint(IEventBus modBus, ModContainer container) {
        NeoForgeNetworkClient.register(CommonEntrypoint.NETWORK, modBus);
        NeoForgeConfigScreen.register(container);
        modBus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpecial(TornLeaf.TYPE, TornLeafParticle::create));
        registerMovingLeaves(modBus);
        registerInsideView(modBus);
        ClientEntrypoint.init();
    }

    private static void registerMovingLeaves(IEventBus modBus) {
        modBus.addListener((RegisterRenderPipelinesEvent event) -> {
            FoliagePipeline pipeline = new FoliagePipeline(RenderPipelines.BLOCK_SNIPPET, RenderType::create);
            pipeline.pipelines().forEach(event::registerPipeline);
            BlockFaces faces = BlockFaces::vanilla;
            if (ModList.get().isLoaded(SodiumBlockFaces.MOD_ID)) {
                faces = new SodiumBlockFaces(faces);
            }
            if (ModList.get().isLoaded(ImmersiveVfxEffects.MOD_ID)) {
                MovingLeaves.INSTANCE.setTerrainEffects(new ImmersiveVfxEffects());
                faces = new ImmersiveVfxFaces(faces);
            }
            MovingLeaves.INSTANCE.setDrawing(pipeline, faces);
        });
        boolean iris = ModList.get().isLoaded(IrisShaderPacks.MOD_ID);
        if (iris) {
            MovingLeaves.INSTANCE.setShaderPacks(new IrisShaderPacks());
        }
        modBus.addListener((RegisterSpriteSourcesEvent event) ->
                event.register(ThinnedLeaves.ID, new ThinnedLeaves(iris).codec()));
        modBus.addListener((ModelEvent.ModifyBakingResult event) -> event.getBakingResult()
                .blockStateModels()
                .replaceAll((state, model) ->
                        state.getBlock() instanceof LeavesBlock ? new NeoForgeLeavesModel(model) : model));
        NeoForge.EVENT_BUS.addListener(
                (ClientTickEvent.Post event) -> MovingLeaves.INSTANCE.tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((SubmitCustomGeometryEvent event) ->
                MovingLeaves.INSTANCE.submit(event.getSubmitNodeCollector(), event.getPoseStack()));
    }

    private static void registerInsideView(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent event) -> event.registerBelow(
                VanillaGuiLayers.CAMERA_OVERLAYS,
                LeafScreen.ID,
                (graphics, frame) -> LeafScreen.INSTANCE.draw(graphics)));
        NeoForge.EVENT_BUS.addListener((ExtractBlockOutlineRenderStateEvent event) -> {
            if (EyesInFoliage.INSTANCE.hidesOutline(event.getBlockState())) {
                event.setCanceled(true);
            }
        });
    }
}
