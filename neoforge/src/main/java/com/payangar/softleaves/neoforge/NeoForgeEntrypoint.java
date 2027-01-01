package com.payangar.softleaves.neoforge;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.foliage.TornLeaf;
import com.payangar.softleaves.vendor.network.NeoForgeNetwork;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

/** NeoForge's entrypoint, on both sides. */
@Mod(CommonEntrypoint.MOD_ID)
public final class NeoForgeEntrypoint {
    public NeoForgeEntrypoint(IEventBus modBus) {
        NeoForgeNetwork.register(CommonEntrypoint.NETWORK, modBus);
        modBus.addListener((RegisterEvent event) ->
                event.register(Registries.PARTICLE_TYPE, TornLeaf.ID, () -> TornLeaf.TYPE));
        CommonEntrypoint.init();
    }
}
