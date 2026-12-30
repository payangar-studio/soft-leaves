package com.payangar.softleaves.fabric.client;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.vendor.network.FabricNetworkClient;
import net.fabricmc.api.ClientModInitializer;

/** Fabric's client entrypoint, named in the generated fabric.mod.json. */
public final class FabricClientEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricNetworkClient.register(CommonEntrypoint.NETWORK);
        ClientEntrypoint.init();
    }
}
