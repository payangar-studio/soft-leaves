package com.payangar.softleaves.neoforge.client;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.particle.TornLeafParticle;
import com.payangar.softleaves.foliage.TornLeaf;
import com.payangar.softleaves.vendor.neoforge.NeoForgeConfigScreen;
import com.payangar.softleaves.vendor.network.client.NeoForgeNetworkClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** NeoForge's client entrypoint, never loaded on a dedicated server. */
@Mod(value = CommonEntrypoint.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntrypoint {
    public NeoForgeClientEntrypoint(IEventBus modBus, ModContainer container) {
        NeoForgeNetworkClient.register(CommonEntrypoint.NETWORK, modBus);
        NeoForgeConfigScreen.register(container);
        modBus.addListener((RegisterParticleProvidersEvent event) ->
                event.registerSpecial(TornLeaf.TYPE, TornLeafParticle::create));
        ClientEntrypoint.init();
    }
}
