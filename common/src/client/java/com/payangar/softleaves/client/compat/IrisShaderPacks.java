package com.payangar.softleaves.client.compat;

import net.irisshaders.iris.api.v0.IrisApi;

/** Asks Iris about shader packs. Loaded only when Iris is there. */
public final class IrisShaderPacks {
    public static final String MOD_ID = "iris";

    private IrisShaderPacks() {}

    public static boolean inUse() {
        return IrisApi.getInstance().isShaderPackInUse();
    }
}
