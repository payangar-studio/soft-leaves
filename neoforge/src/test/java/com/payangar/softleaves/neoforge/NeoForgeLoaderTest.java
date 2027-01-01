package com.payangar.softleaves.neoforge;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.CommonEntrypoint;
import net.neoforged.fml.ModList;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** NeoForge loads the mod, with its mixins applied. */
@ExtendWith(EphemeralTestServerProvider.class)
class NeoForgeLoaderTest {
    @Test
    void theModIsLoaded() {
        assertTrue(ModList.get().isLoaded(CommonEntrypoint.MOD_ID));
    }
}
