package com.payangar.softleaves.fabric;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.CommonEntrypoint;
import net.fabricmc.loader.api.FabricLoader;
import org.junit.jupiter.api.Test;

/** Fabric Loader loads the mod, with its mixins applied. */
class FabricLoaderTest {
    @Test
    void theModIsLoaded() {
        assertTrue(FabricLoader.getInstance().isModLoaded(CommonEntrypoint.MOD_ID));
    }
}
