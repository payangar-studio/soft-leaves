package com.payangar.softleaves.gametest;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.particle.TornLeafParticle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.FoliageColor;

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

            leavesFlyInTheColourOfTheirBlock(context, world);
        }
    }

    /** Spruce has a colour of its own, whatever the biome, which only the client knows. */
    private static void leavesFlyInTheColourOfTheirBlock(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("execute at @p run fill ~-1 ~ ~-3 ~1 ~2 ~3 spruce_leaves[persistent=true]");
        world.getServer().runCommand("execute at @p run tp @p ~ ~3.5 ~");
        List<Integer> colours = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            context.waitTick();
            colours.addAll(context.computeOnClient(client -> flyingLeaves(client.particleEngine)));
        }
        check(!colours.isEmpty(), "no leaf flies");
        int spruce = FoliageColor.FOLIAGE_EVERGREEN;
        check(
                colours.stream().allMatch(colour -> colour == spruce),
                "leaves fly in other colours than spruce's: " + colours.stream().distinct().map(Integer::toHexString).toList());
    }

    // The engine shows none of its particles, nor a particle its colour.
    private static List<Integer> flyingLeaves(ParticleEngine engine) {
        try {
            Field groups = ParticleEngine.class.getDeclaredField("particles");
            Field particles = ParticleGroup.class.getDeclaredField("particles");
            groups.setAccessible(true);
            particles.setAccessible(true);
            List<Integer> colours = new ArrayList<>();
            for (Object group : ((Map<?, ?>) groups.get(engine)).values()) {
                for (Object particle : (Queue<?>) particles.get(group)) {
                    if (particle instanceof TornLeafParticle) {
                        colours.add(ARGB.colorFromFloat(
                                1.0F, colour(particle, "rCol"), colour(particle, "gCol"), colour(particle, "bCol")));
                    }
                }
            }
            return colours;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static float colour(Object particle, String part) throws ReflectiveOperationException {
        Field field = SingleQuadParticle.class.getDeclaredField(part);
        field.setAccessible(true);
        return field.getFloat(particle);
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
