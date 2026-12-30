package com.payangar.softleaves.gametest;

import com.payangar.softleaves.CommonEntrypoint;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * A player with their head in a lone leaves block, whose faces vanilla culls from the inside: the
 * view narrows, and the block is drawn around them.
 */
public class FoliageClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            float inAir = fieldOfView(context);

            world.getServer().runCommand("execute at @p run setblock ~ ~1 ~ oak_leaves[persistent=true]");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender();

            check(fieldOfView(context) < inAir, "the view does not narrow in foliage");
            check(
                    context.computeOnClient(client -> CommonEntrypoint.NETWORK.receivedConfig().synced()),
                    "the server did not send its settings");
            context.takeScreenshot("in_foliage");
        }
    }

    private static float fieldOfView(ClientGameTestContext context) {
        return context.computeOnClient(client -> client.player.getFieldOfViewModifier(true, 1.0F));
    }

    private static void check(boolean condition, String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
