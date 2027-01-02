package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.Shots;
import java.awt.image.BufferedImage;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** From inside foliage, the faces where it ends are there, ahead as below: the world behind shows in their holes only. */
public class OuterFacesClientGameTest implements FabricClientGameTest {
    /** Of the screen, which the outer face looked at covers, and no other face. */
    private static final double MIDDLE = 0.3;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            context.runOnClient(client -> {
                client.options.hideGui = !client.options.hideGui;
                ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.LEAVES_ON_SCREEN, false);
            });
            // The world behind is magenta, and nothing holds the player but the lack of gravity.
            run(
                    "gamerule send_command_feedback false",
                    "gamerule spawn_mobs false",
                    "gamerule random_tick_speed 0",
                    "gamerule advance_time false",
                    "time set noon",
                    "effect give @p night_vision infinite 0 true",
                    "attribute @p minecraft:gravity base set 0",
                    "fill -12 94 -12 12 112 12 magenta_concrete hollow",
                    "tp @p 0.5 100 1.05 0 0");
            settle();
            double ahead = behind(shot("ahead_open_air"));
            check(ahead > 0.95, "the wall covers only " + ahead + " of the view");
            // The eyes are in the last block, across it from the side where foliage ends, then from its bottom.
            run("fill -3 100 -3 3 104 1 oak_leaves[persistent=true]");
            settle();
            ahead = behind(shot("ahead"));
            run("tp @p 0.5 99.33 0.5 0 90");
            settle();
            double below = behind(shot("below"));
            check(ahead < 0.65 && below < 0.65, "the world behind covers " + ahead + " ahead and " + below + " below");
        } finally {
            context.runOnClient(client -> {
                client.options.hideGui = !client.options.hideGui;
                ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.LEAVES_ON_SCREEN, true);
            });
        }
    }

    private static double behind(BufferedImage image) {
        return Shots.magenta(Shots.middle(image, MIDDLE));
    }

    private BufferedImage shot(String name) {
        return Shots.take(context, "outer_faces_" + name);
    }

    private void run(String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    private void settle() {
        context.waitTicks(40);
        world.getClientLevel().waitForChunksRender();
    }

    private static void check(boolean condition, String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
