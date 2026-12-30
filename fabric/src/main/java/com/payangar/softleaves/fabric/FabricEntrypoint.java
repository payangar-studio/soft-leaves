package com.payangar.softleaves.fabric;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.vendor.network.FabricNetwork;
import net.fabricmc.api.ModInitializer;

/** Fabric's entrypoint, named in the generated fabric.mod.json. */
public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricNetwork.register(CommonEntrypoint.NETWORK);
        CommonEntrypoint.init();
    }
}
