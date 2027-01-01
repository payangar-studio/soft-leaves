package com.payangar.softleaves.neoforge.client;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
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
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;

/** NeoForge's client entrypoint, never loaded on a dedicated server. */
@Mod(value = CommonEntrypoint.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntrypoint {
    public NeoForgeClientEntrypoint(IEventBus modBus, ModContainer container) {
        NeoForgeNetworkClient.register(CommonEntrypoint.NETWORK, modBus);
        NeoForgeConfigScreen.register(container);
        ParticleProvider<BlockParticleOption> tornLeaf = TornLeafParticle::create;
        modBus.addListener((RegisterEvent event) ->
                event.register(ClientRegistries.PARTICLE_PROVIDER, TornLeaf.ID, () -> tornLeaf));
        registerMovingLeaves(modBus);
        registerInsideView(modBus);
        ClientEntrypoint.init();
    }

    private static void registerMovingLeaves(IEventBus modBus) {
        modBus.addListener((RegisterRenderPipelinesEvent event) -> {
            FoliagePipeline pipeline = new FoliagePipeline(RenderType::create);
            pipeline.pipelines().forEach(each -> event.registerStaticPipeline(each, RenderPassLayouts.COLOR_DEPTH));
            BlockFaces faces = BlockFaces::vanilla;
            MovingLeaves.INSTANCE.setDrawing(
                    pipeline, ModList.get().isLoaded(SodiumBlockFaces.MOD_ID) ? new SodiumBlockFaces(faces) : faces);
        });
        boolean iris = ModList.get().isLoaded(IrisShaderPacks.MOD_ID);
        if (iris) {
            MovingLeaves.INSTANCE.setShaderPacks(new IrisShaderPacks());
        }
        modBus.addListener((RegisterEvent event) -> event.register(
                ClientRegistries.SPRITE_SOURCE_TYPE, ThinnedLeaves.ID, () -> new ThinnedLeaves(iris).codec()));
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
        modBus.addListener((RegisterHudLayersEvent event) -> event.registerBelow(
                VanillaHudLayers.CAMERA_OVERLAYS,
                LeafScreen.ID,
                LeafScreen.INSTANCE::draw));
        NeoForge.EVENT_BUS.addListener((ExtractBlockOutlineRenderStateEvent event) -> {
            if (EyesInFoliage.INSTANCE.hidesOutline(event.getBlockState())) {
                event.setCanceled(true);
            }
        });
    }
}
