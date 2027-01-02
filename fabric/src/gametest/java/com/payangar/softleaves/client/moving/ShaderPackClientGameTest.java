package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.Shots;
import com.payangar.softleaves.client.compat.IrisShaderPacks;
import com.payangar.softleaves.client.inside.EyesInFoliage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.CameraType;

/**
 * Foliage drawn by a small shader pack, which shows whatever its leaves would lose: the name of their block
 * and its middle, their normal, their occlusion and their shadow. Runs with the {@code iris} test profile only.
 */
public class ShaderPackClientGameTest implements FabricClientGameTest {
    private static final String PACK = "soft_leaves_test";

    private static final List<String> FILES = List.of(
            "shaders.properties",
            "block.properties",
            "gbuffers_terrain.vsh",
            "gbuffers_terrain.fsh",
            "shadow.vsh",
            "shadow.fsh");

    private static final String STAND = "{Invisible:1b,NoGravity:1b}";

    /** What a pixel may be off by, on each channel. */
    private static final int SHADE = 8;

    /** How many pixels may be off by more: the edges of the shadows. */
    private static final int FEW = 600;

    private static final int MANY = 2000;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded(IrisShaderPacks.MOD_ID)) {
            return;
        }
        this.context = context;
        install();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            context.runOnClient(client -> {
                client.options.hideGui = !client.options.hideGui;
                ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.LEAVES_ON_SCREEN, false);
            });
            run(
                    "gamerule send_command_feedback false",
                    "gamerule spawn_mobs false",
                    "gamerule random_tick_speed 0",
                    "gamerule advance_time false",
                    "time set 3000",
                    "fill -10 98 -10 10 98 14 stone",
                    "fill -10 99 -10 10 110 14 air",
                    "fill -3 99 1 3 102 3 oak_leaves[persistent=true]",
                    "tp @p 0.5 101 -4.5 0 15");
            settle();
            usePack(true);
            check(context.computeOnClient(client -> IrisApi.getInstance().isShaderPackInUse()), "no pack in use");

            leavesOutOfTheMeshLookTheSame();
            leavesMoveAroundABody();
            theLeavesAroundTheEyesOpen();
            theOuterFacesShowFromInside();
            theBodyIsSeenThroughFoliage();
        } finally {
            usePack(false);
            context.runOnClient(client -> {
                client.options.hideGui = !client.options.hideGui;
                ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.LEAVES_ON_SCREEN, true);
            });
        }
    }

    private void leavesOutOfTheMeshLookTheSame() {
        BufferedImage mesh = shot("mesh");
        // Barely in the hedge: it pushes nothing that can be seen.
        run("summon armor_stand 0.5 100 0.751 " + STAND);
        settle();
        check(leavesAreOut(), "no leaves left the mesh");
        same("out of the mesh", mesh, shot("out"));
        // The pack turned off and on while they are out.
        usePack(false);
        usePack(true);
        check(leavesAreOut(), "leaves went back to the mesh with the pack");
        same("once the pack is back", mesh, shot("pack_again"));
        run("kill @e[type=armor_stand]");
        context.waitFor(client -> MovingLeaves.INSTANCE.leaves.blocks().isEmpty());
        settle();
        same("back in the mesh", mesh, shot("back"));
    }

    private void leavesMoveAroundABody() {
        BufferedImage still = shot("still");
        run("summon armor_stand 0.5 100 0.9 " + STAND);
        settle();
        check(Shots.differences(SHADE, still, shot("moved")) > MANY, "leaves do not move around a body");
        run("kill @e[type=armor_stand]");
        context.waitFor(client -> MovingLeaves.INSTANCE.leaves.blocks().isEmpty());
    }

    private void theLeavesAroundTheEyesOpen() {
        run("fill -4 99 -4 4 106 4 oak_leaves[persistent=true]", "tp @p 0.5 99 0.5 0 0");
        settle();
        check(
                context.computeOnClient(client -> EyesInFoliage.INSTANCE.entered() > 0.9F),
                "no leaves open around the eyes");
        shot("inside");
    }

    /** The world behind, magenta, shows in the holes of the face where foliage ends only. */
    private void theOuterFacesShowFromInside() {
        run(
                "fill -4 99 -4 4 106 4 air",
                "fill -14 99 12 14 112 12 magenta_concrete",
                "tp @p 0.5 99 1.05 0 0");
        settle();
        double open = Shots.magenta(Shots.middle(shot("outer_faces_open_air"), 0.3));
        run("fill -3 99 -3 3 104 1 oak_leaves[persistent=true]");
        settle();
        double behind = Shots.magenta(Shots.middle(shot("outer_faces"), 0.3));
        run("fill -14 99 12 14 112 12 air");
        check(open > 0.8 && behind < 0.65 * open, "the world behind covers " + open + " then " + behind + " of the view");
    }

    private void theBodyIsSeenThroughFoliage() {
        run("fill -10 98 -10 10 98 14 stone", "fill -10 99 -10 10 110 14 air", "tp @p 0.5 99 0.5 0 0");
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        settle();
        BufferedImage open = shot("third_person_open_air");
        // The camera is in it, 4 blocks behind the player.
        run("fill -3 99 -5 3 103 -2 oak_leaves[persistent=true]");
        settle();
        BufferedImage expected = Shots.middle(open, 0.06);
        int hidden = Shots.differences(SHADE, expected, Shots.middle(shot("third_person_hedge"), 0.06));
        int area = expected.getWidth() * expected.getHeight();
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        check(hidden < area / 5, "leaves hide " + hidden + " of " + area + " pixels of the body");
    }

    private boolean leavesAreOut() {
        return context.computeOnClient(client -> {
            var blocks = MovingLeaves.INSTANCE.leaves.blocks().values();
            return !blocks.isEmpty() && blocks.stream().allMatch(LeavesOutOfMesh.Block::isOut);
        });
    }

    private static void install() {
        Path shaders = FabricLoader.getInstance().getGameDir().resolve("shaderpacks/" + PACK + "/shaders");
        try {
            Files.createDirectories(shaders);
            for (String name : FILES) {
                try (InputStream file =
                        ShaderPackClientGameTest.class.getResourceAsStream("/shaderpack/shaders/" + name)) {
                    Files.write(shaders.resolve(name), file.readAllBytes());
                }
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private void usePack(boolean use) {
        context.runOnClient(client -> {
            Iris.getIrisConfig().setShaderPackName(PACK);
            IrisApi.getInstance().getConfig().setShadersEnabledAndApply(use);
        });
        settle();
    }

    private void run(String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    private void settle() {
        context.waitTicks(40);
        if (world != null && context.computeOnClient(client -> client.level != null)) {
            world.getClientLevel().waitForChunksRender();
        }
    }

    private BufferedImage shot(String name) {
        return Shots.take(context, "shader_pack_" + name);
    }

    private static void same(String scene, BufferedImage expected, BufferedImage actual) {
        int differences = Shots.differences(SHADE, expected, actual);
        check(differences <= FEW, scene + ": " + differences + " pixels differ");
    }

    private static void check(boolean condition, String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
