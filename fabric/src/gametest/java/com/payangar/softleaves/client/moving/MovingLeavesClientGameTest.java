package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.mixin.client.LevelRendererAccessor;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.core.BlockPos;

/**
 * A hedge before the camera, whose leaves are taken out of the mesh by a body that barely touches them:
 * they look as in the mesh, whatever changes around them. Then the body goes in, and they move.
 */
public class MovingLeavesClientGameTest implements FabricClientGameTest {
    /** What a pixel may be off by, on each channel: at night, the light of the blocks flickers. */
    private static final int DAY = 2;

    private static final int NIGHT = 8;

    /** How many pixels may be off by more: Sodium rounds the vertices of its meshes. */
    private static final int FEW = 200;

    private static final int MANY = 2000;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            // The vignette follows the light for a while.
            context.runOnClient(client -> client.gui.hud.toggle());
            run(
                    "gamerule send_command_feedback false",
                    "gamerule spawn_mobs false",
                    "gamerule random_tick_speed 0",
                    "gamerule advance_time false",
                    "time set noon",
                    "fill -10 98 -8 10 98 14 stone",
                    "fill -10 99 -8 10 110 14 air",
                    "fill -3 99 1 3 102 3 oak_leaves[persistent=true]",
                    "setblock 0 99 2 oak_log",
                    "fill 1 99 1 2 100 1 azalea_leaves[persistent=true]",
                    "tp @p 0.5 99 -4.5 0 0");
            settle();

            leavesOutOfTheMeshLookTheSame("day");
            context.runOnClient(client -> client.options.cutoutLeaves().set(false));
            settle();
            leavesOutOfTheMeshLookTheSame("opaque");
            context.runOnClient(client -> client.options.cutoutLeaves().set(true));
            settle();

            run("fillbiome -8 96 -8 -1 111 15 badlands");
            // Over the fewest blocks, for the colour to change a lot within each.
            context.runOnClient(client -> client.options.biomeBlendRadius().set(1));
            settle();
            leavesOutOfTheMeshLookTheSame("between_biomes");
            theSamplerFollowsTheOptions();

            run("time set midnight");
            settle();
            changesReachLeavesOutOfTheMesh("light", "setblock -1 101 0 glowstone");
            changesReachLeavesOutOfTheMesh("broken", "setblock -1 100 1 air");
            changesReachLeavesOutOfTheMesh("log", "setblock 0 101 1 oak_log");

            run("time set noon");
            settle();
            leavesMoveAroundABody();
            anArrowShakesLeavesAllAlongItsWay();
            aFrozenArrowLeavesThemStill();
            context.runOnClient(client -> client.gui.hud.toggle());
        }
    }

    private void leavesOutOfTheMeshLookTheSame(String scene) {
        BufferedImage inside = shot(scene + "_in_mesh");
        takeOut();
        same(scene, DAY, inside, shot(scene + "_out"));
        putBack();
        same(scene + ", back in the mesh", DAY, inside, shot(scene + "_back"));
    }

    private void changesReachLeavesOutOfTheMesh(String scene, String change) {
        takeOut();
        BufferedImage before = shot(scene + "_before");
        run(change);
        settle();
        BufferedImage out = shot(scene + "_out");
        check(differences(NIGHT, before, out) > MANY, scene + ": the change does not show");
        putBack();
        same(scene, NIGHT, shot(scene + "_in_mesh"), out);
    }

    private void leavesMoveAroundABody() {
        BufferedImage still = shot("still");
        run("summon armor_stand 0.5 100 0.9 " + STAND);
        settle();
        check(differences(NIGHT, still, shot("moved")) > MANY, "leaves do not move around a body");
        // As with a shader pack, which does not draw the leaves out of the mesh.
        context.runOnClient(client -> MovingLeaves.INSTANCE.setShaderPackInUse(() -> true));
        waitUntilBack();
        same("with a shader pack", NIGHT, still, shot("shader_pack"));
        context.runOnClient(client -> MovingLeaves.INSTANCE.setShaderPackInUse(() -> false));
        context.runOnClient(client -> ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.MOVING_FOLIAGE, false));
        settle();
        waitUntilBack();
        same("with the setting off", NIGHT, still, shot("setting_off"));
        context.runOnClient(client -> ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.MOVING_FOLIAGE, true));
        settle();
        putBack();
        same("once the body is gone", NIGHT, still, shot("gone"));
    }

    private void anArrowShakesLeavesAllAlongItsWay() {
        // The log would stop it: through the other end of the hedge.
        run("summon arrow 2.5 101.5 -2 {Motion:[0.0,0.0,2.5]}");
        double nearest = Double.MAX_VALUE;
        double farthest = 0.0;
        for (int i = 0; i < 10; i++) {
            context.waitTick();
            for (double z : context.computeOnClient(client -> MovingLeaves.INSTANCE.field.springs().stream()
                    .map(spring -> spring.at.z)
                    .toList())) {
                nearest = Math.min(nearest, z);
                farthest = Math.max(farthest, z);
            }
        }
        check(nearest < 1.5 && farthest > 2.5, "the arrow shook leaves from " + nearest + " to " + farthest);
        run("kill @e[type=arrow]");
        waitUntilBack();
    }

    private void aFrozenArrowLeavesThemStill() {
        run("summon arrow 2.5 101.5 0.5 {NoGravity:1b,Motion:[0.0,0.0,0.6]}");
        context.waitFor(client -> !MovingLeaves.INSTANCE.field.springs().isEmpty());
        run("tick freeze");
        context.waitTicks(60);
        int moving = context.computeOnClient(client -> MovingLeaves.INSTANCE.field.springs().size());
        run("tick unfreeze", "kill @e[type=arrow]");
        check(moving == 0, "leaves move around a frozen arrow");
        waitUntilBack();
    }

    private void theSamplerFollowsTheOptions() {
        for (TextureFilteringMethod method : new TextureFilteringMethod[] {
            TextureFilteringMethod.ANISOTROPIC, TextureFilteringMethod.NONE
        }) {
            context.runOnClient(client -> client.options.textureFiltering().set(method));
            settle();
            takeOut();
            boolean same = context.computeOnClient(client -> MovingLeaves.INSTANCE.pipeline.blockSampler.getMaxAnisotropy()
                    == ((LevelRendererAccessor) client.levelRenderer)
                            .softleaves$getChunkLayerSampler()
                            .getMaxAnisotropy());
            check(same, method + ": the leaves out of the mesh are not sampled as the terrain");
            putBack();
        }
    }

    private static final String STAND = "{Invisible:1b,NoGravity:1b}";

    /** An invisible body a thousandth of a block into the hedge: it pushes nothing that can be seen. */
    private void takeOut() {
        run("summon armor_stand 0.5 100 0.751 " + STAND);
        settle();
        Map<BlockPos, Boolean> out = context.computeOnClient(client -> {
            Map<BlockPos, Boolean> blocks = new HashMap<>();
            MovingLeaves.INSTANCE.leaves.blocks().forEach((pos, block) -> blocks.put(BlockPos.of(pos), block.isOut()));
            return blocks;
        });
        check(!out.isEmpty(), "no leaves left the mesh");
        check(!out.containsValue(false), "leaves wait for a mesh: " + out);
    }

    private void putBack() {
        run("kill @e[type=armor_stand]");
        waitUntilBack();
    }

    private void waitUntilBack() {
        context.waitFor(client -> MovingLeaves.INSTANCE.leaves.blocks().isEmpty());
        settle();
    }

    private void run(String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    private void settle() {
        context.waitTicks(30);
        world.getConnection().waitForChunksRender();
    }

    private BufferedImage shot(String name) {
        // Leaves fall off the hedge now and then.
        context.runOnClient(client -> client.particleEngine.clearParticles());
        Path path = context.takeScreenshot("moving_leaves_" + name);
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void same(String scene, int shade, BufferedImage expected, BufferedImage actual) {
        int differences = differences(shade, expected, actual);
        check(differences <= FEW, scene + ": " + differences + " pixels differ");
    }

    private static int differences(int shade, BufferedImage expected, BufferedImage actual) {
        int differences = 0;
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                int a = expected.getRGB(x, y);
                int b = actual.getRGB(x, y);
                int off = 0;
                for (int shift = 0; shift < 24; shift += 8) {
                    off = Math.max(off, Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)));
                }
                differences += off > shade ? 1 : 0;
            }
        }
        return differences;
    }

    private static void check(boolean condition, String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
