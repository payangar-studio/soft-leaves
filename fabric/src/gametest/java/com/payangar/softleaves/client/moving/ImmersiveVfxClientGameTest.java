package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.client.Shots;
import com.payangar.softleaves.client.compat.ImmersiveVfxEffects;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.CloudStatus;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * A hedge half under a roof, with the shadows and the sway of ImmersiveVFX: the leaves out of the mesh have
 * them too. Runs only when it is there, with a local test profile: its license keeps it out of the repository.
 */
public class ImmersiveVfxClientGameTest implements FabricClientGameTest {
    /** What moves or changes by itself in its world, apart from the leaves. */
    private static final List<String> RESTLESS = List.of(
            "leaves",
            "specks",
            "fireflies",
            "pollenAndSpores",
            "groundMist",
            "weatherMist",
            "lowFog",
            "windGusts",
            "lightRays",
            "atmosphericFog",
            "dynamicFog");

    private static final String STAND = "{Invisible:1b,NoGravity:1b}";

    /** What a pixel may be off by, on each channel. */
    private static final int SHADE = 8;

    /** How many pixels may be off by more: Sodium rounds the vertices of its meshes, which moves their edges. */
    private static final int FEW = 1000;

    private static final int MANY = 5000;

    /** A resource pack. */
    private static final String BROKEN = "broken_shaders";

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded(ImmersiveVfxEffects.MOD_ID)) {
            return;
        }
        this.context = context;
        RESTLESS.forEach(name -> option(name, "false"));
        effects(true, false);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.cloudStatus().set(CloudStatus.OFF);
            });
            run(
                    "gamerule send_command_feedback false",
                    "gamerule spawn_mobs false",
                    "gamerule random_tick_speed 0",
                    "gamerule advance_time false",
                    "time set 4000",
                    "fill -10 98 -10 10 98 14 stone",
                    "fill -10 99 -10 10 112 14 air",
                    "fill -3 99 1 3 102 3 oak_leaves[persistent=true]",
                    "tp @p 0.5 99 -1.8 0 0");
            settle();

            theRoofCastsItsShadowOnTheLeaves();
            theLeavesSwayInStep();
            theLeavesFollowTheOptions();
            aPackThatBreaksTheShadersTakesOnlyTheEffects();
            leavesMoveAroundABody();
        } finally {
            context.runOnClient(client -> client.gui.hud.toggle());
        }
    }

    private void theRoofCastsItsShadowOnTheLeaves() {
        BufferedImage sunny = shot("sunny");
        run("fill -10 106 -2 0 106 6 stone");
        settle();
        check(Shots.differences(SHADE, sunny, shot("roof")) > MANY, "the roof casts no shadow");
        leavesOutOfTheMeshLookTheSame("shadow");
        // Its simpler shadows, over the light of the game.
        option("shadowMode", "NORMAL");
        settle();
        leavesOutOfTheMeshLookTheSame("normal_shadow");
        option("shadowMode", "ENHANCED");
    }

    private void theLeavesSwayInStep() {
        effects(true, true);
        run("tick freeze");
        settle();
        BufferedImage before = null;
        for (int i = 0; i < 3; i++) {
            BufferedImage mesh = leavesOutOfTheMeshLookTheSame("sway_" + i);
            check(before == null || Shots.differences(SHADE, before, mesh) > MANY, "the leaves of the mesh do not sway");
            before = mesh;
            run("tick step 10");
            settle();
        }
    }

    /** Changed while leaves are out of the mesh. */
    private void theLeavesFollowTheOptions() {
        takeOut();
        effects(false, true);
        settle();
        BufferedImage swaying = shot("sway_alone_out");
        effects(false, false);
        settle();
        BufferedImage still = shot("plain_out");
        putBack();
        same("without shadows or sway", shot("plain_mesh"), still);
        effects(false, true);
        settle();
        same("with the sway alone", shot("sway_alone_mesh"), swaying);
        check(Shots.differences(SHADE, still, swaying) > MANY, "the leaves do not follow the options");
    }

    /** Its resource pack may come, and go, at any time. */
    private void aPackThatBreaksTheShadersTakesOnlyTheEffects() {
        effects(true, true);
        takeOut();
        breakShaders(true);
        settle();
        effects(false, false);
        settle();
        BufferedImage out = shot("broken_out");
        putBack();
        same("with broken shaders", shot("broken_mesh"), out);
        breakShaders(false);
        effects(true, false);
        settle();
        leavesOutOfTheMeshLookTheSame("mended");
    }

    private void breakShaders(boolean broken) {
        CompletableFuture<Void> reload = context.computeOnClient(client -> {
            writeBrokenPack(client.getResourcePackDirectory().resolve(BROKEN));
            PackRepository packs = client.getResourcePackRepository();
            packs.reload();
            check(broken ? packs.addPack("file/" + BROKEN) : packs.removePack("file/" + BROKEN), "no such pack");
            return client.reloadResourcePacks();
        });
        context.waitFor(client -> reload.isDone());
    }

    private static void writeBrokenPack(Path pack) {
        try {
            Path shader = pack.resolve("assets/soft_leaves/shaders/core/foliage_immersivevfx.fsh");
            Files.createDirectories(shader.getParent());
            Files.writeString(
                    pack.resolve("pack.mcmeta"),
                    "{\"pack\": {\"description\": \"\", \"min_format\": %1$d, \"max_format\": %1$d}}"
                            .formatted(SharedConstants.RESOURCE_PACK_FORMAT_MAJOR));
            Files.writeString(shader, "#version 330\nvoid main() { broken }\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void leavesMoveAroundABody() {
        effects(true, true);
        settle();
        BufferedImage still = shot("still");
        run("summon armor_stand 0.5 100 0.9 " + STAND);
        settle();
        check(Shots.differences(SHADE, still, shot("moved")) > MANY, "leaves do not move around a body");
        run("tick unfreeze");
        putBack();
    }

    /** @return them in the mesh */
    private BufferedImage leavesOutOfTheMeshLookTheSame(String scene) {
        BufferedImage mesh = shot(scene + "_mesh");
        takeOut();
        same(scene, mesh, shot(scene + "_out"));
        putBack();
        same(scene + ", back in the mesh", mesh, shot(scene + "_back"));
        return mesh;
    }

    /** An invisible body barely in the hedge: it pushes nothing that can be seen. */
    private void takeOut() {
        run("summon armor_stand 0.5 100 0.751 " + STAND);
        settle();
        check(
                context.computeOnClient(client -> {
                    var blocks = MovingLeaves.INSTANCE.leaves.blocks().values();
                    return !blocks.isEmpty() && blocks.stream().allMatch(LeavesOutOfMesh.Block::isOut);
                }),
                "no leaves left the mesh");
    }

    private void putBack() {
        run("kill @e[type=armor_stand]");
        context.waitFor(client -> MovingLeaves.INSTANCE.leaves.blocks().isEmpty());
        settle();
    }

    private void effects(boolean shadows, boolean sway) {
        option("shadows", String.valueOf(shadows));
        option("movingLeaves", String.valueOf(sway));
    }

    /** As its screen of options does. It has no API for it. */
    private void option(String name, String value) {
        context.runOnClient(client -> {
            try {
                Class<?> settings = Class.forName("com.shinyflvres.immersivevfx.VfxSettings");
                Field option = settings.getField(name);
                boolean choice = option.getType().isEnum();
                option.set(null, choice ? option.getType().getField(value).get(null) : (Object) Boolean.valueOf(value));
                settings.getMethod("changed").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private void run(String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    private void settle() {
        context.waitTicks(40);
        world.getConnection().waitForChunksRender();
    }

    private BufferedImage shot(String name) {
        return Shots.take(context, "immersivevfx_" + name);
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
