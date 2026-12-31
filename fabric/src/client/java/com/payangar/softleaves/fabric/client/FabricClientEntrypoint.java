package com.payangar.softleaves.fabric.client;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.particle.TornLeafParticle;
import com.payangar.softleaves.foliage.TornLeaf;
import com.payangar.softleaves.vendor.network.FabricNetworkClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

/** Fabric's client entrypoint, named in the generated fabric.mod.json. */
public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricNetworkClient.register(CommonEntrypoint.NETWORK);
        ParticleProviderRegistry.getInstance().register(TornLeaf.TYPE, TornLeafParticle::create);
        ClientEntrypoint.init();
    }
}
