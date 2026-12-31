package com.payangar.softleaves;

import com.payangar.softleaves.vendor.config.ConfigSchema;
import com.payangar.softleaves.vendor.config.ModSide;
import com.payangar.softleaves.vendor.config.Scope;
import com.payangar.softleaves.vendor.config.Setting;
import com.payangar.softleaves.vendor.network.ModNetwork;

/** Code shared by every loader and both sides. */
public final class CommonEntrypoint {
    public static final String MOD_ID = "soft_leaves";

    /** The mod's settings: define each one here, before {@link #SCHEMA} builds them. */
    private static final ConfigSchema.Builder CONFIG = ConfigSchema.builder(MOD_ID, ModSide.BOTH_REQUIRED);

    /**
     * How hard foliage brakes whatever moves through it, as a multiplier of the tuned drag. Of the
     * server scope: both sides simulate movement, and must brake it alike.
     */
    public static final Setting<Double> RESISTANCE =
            CONFIG.define(Setting.decimal("resistance", Scope.SERVER, 1.0, 0.0, 3.0));

    /** Whether foliage moves around whatever goes through it, on this client's screen. */
    public static final Setting<Boolean> MOVING_FOLIAGE =
            CONFIG.define(Setting.bool("moving_foliage", Scope.CLIENT, true));

    /** Whether leaves hold to the edges of the screen, and brush past, with the head in foliage. */
    public static final Setting<Boolean> LEAVES_ON_SCREEN =
            CONFIG.define(Setting.bool("leaves_on_screen", Scope.CLIENT, true));

    /**
     * The mod's settings, which {@link #NETWORK} syncs and the client entrypoint gives to the
     * generated config screen.
     */
    public static final ConfigSchema SCHEMA = CONFIG.build();

    /**
     * What the shared library does over the network for this mod: the check of the other side, the
     * sync of the server settings. Each loader's entrypoints register it.
     */
    public static final ModNetwork NETWORK = new ModNetwork(SCHEMA);

    private CommonEntrypoint() {}

    /** The value of {@link #RESISTANCE} for the world simulated on this side. */
    public static double resistance(boolean clientSide) {
        return clientSide ? NETWORK.receivedConfig().get(RESISTANCE) : NETWORK.serverConfig().get(RESISTANCE);
    }

    /** Called once by each loader when the mod loads. */
    public static void init() {}
}
