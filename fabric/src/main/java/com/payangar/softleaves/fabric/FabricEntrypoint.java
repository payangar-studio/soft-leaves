package com.payangar.softleaves.fabric;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.foliage.TornLeaf;
import com.payangar.softleaves.vendor.network.FabricNetwork;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Fabric's entrypoint, named in the generated fabric.mod.json. */
public final class FabricEntrypoint implements ModInitializer {
    @Override
    public void onInitialize() {
        FabricNetwork.register(CommonEntrypoint.NETWORK);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, TornLeaf.ID, TornLeaf.TYPE);
        CommonEntrypoint.init();
    }
}
