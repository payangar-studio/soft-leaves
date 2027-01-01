package com.payangar.softleaves.gametest;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.Shots;
import com.payangar.softleaves.client.particle.TornLeafParticle;
import com.payangar.softleaves.foliage.TornLeaf;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.block.Blocks;

/**
 * A player with their head in a lone leaves block, whose faces vanilla culls from the inside: the
 * view narrows, and the block is drawn around them.
 */
public class FoliageClientGameTest implements FabricClientGameTest {
    /** What vanilla gives the falling leaves of both azaleas. */
    private static final int AZALEA = -9399763;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getClientLevel().waitForChunksRender();
            float inAir = fieldOfView(context);

            world.getServer().runCommand("execute at @p run setblock ~ ~1 ~ oak_leaves[persistent=true]");
            context.waitTicks(20);
            world.getClientLevel().waitForChunksRender();

            check(fieldOfView(context) < inAir, "the view does not narrow in foliage");
            check(
                    context.computeOnClient(client -> CommonEntrypoint.NETWORK.receivedConfig().synced()),
                    "the server did not send its settings");
            Shots.save(context, "in_foliage");

            leavesFlyInTheColourOfTheirBlock(context, world);
            aLeafFallsBackFromACeiling(context, world);
        }
    }

    /** Only the client knows the colour of a block; an azalea gives its own to its falling leaves. */
    private static void leavesFlyInTheColourOfTheirBlock(ClientGameTestContext context, TestSingleplayerContext world) {
        leavesFlyIn(context, world, "spruce_leaves", FoliageColor.FOLIAGE_EVERGREEN);
        leavesFlyIn(context, world, "azalea_leaves", AZALEA);
    }

    private static void leavesFlyIn(
            ClientGameTestContext context, TestSingleplayerContext world, String block, int expected) {
        world.getServer().runCommand("execute at @p run fill ~-1 ~ ~-3 ~1 ~2 ~3 " + block + "[persistent=true]");
        world.getServer().runCommand("execute at @p run tp @p ~ ~3.5 ~");
        List<Integer> colours = new ArrayList<>();
        // The fall, then the leaves, go through the network: they may be late.
        for (int i = 0; i < 10 || colours.isEmpty() && i < 60; i++) {
            context.waitTick();
            colours.addAll(context.computeOnClient(client -> flyingLeaves(client.particleEngine).stream()
                    .map(FoliageClientGameTest::colourOf)
                    .toList()));
        }
        check(!colours.isEmpty(), "no leaf flies off " + block);
        check(
                colours.stream().allMatch(colour -> colour == expected),
                block + " sheds leaves of other colours: "
                        + colours.stream().distinct().map(Integer::toHexString).toList());
        context.runOnClient(client -> client.particleEngine.clearParticles());
    }

    /** Thrown against a ceiling, a leaf comes down again. */
    private static void aLeafFallsBackFromACeiling(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("execute at @p run fill ~-2 ~6 ~-2 ~2 ~6 ~2 stone");
        context.waitTicks(5);
        double start = context.computeOnClient(client -> {
            client.particleEngine.clearParticles();
            BlockPos below = client.player.blockPosition().above(5);
            client.particleEngine.createParticle(
                    new BlockParticleOption(TornLeaf.TYPE, Blocks.OAK_LEAVES.defaultBlockState()),
                    below.getX() + 0.5,
                    below.getY() + 0.5,
                    below.getZ() + 0.5,
                    0.0,
                    0.3,
                    0.0);
            return below.getY() + 0.5;
        });
        context.waitTicks(60);
        List<Double> heights = context.computeOnClient(client -> flyingLeaves(client.particleEngine).stream()
                .map(leaf -> leaf.getBoundingBox().minY)
                .toList());
        check(
                heights.size() == 1 && heights.getFirst() < start,
                "the leaf hangs from the ceiling: " + heights + ", thrown from " + start);
    }

    // The engine shows none of its particles, nor a particle its colour.
    private static List<TornLeafParticle> flyingLeaves(ParticleEngine engine) {
        try {
            Field groups = ParticleEngine.class.getDeclaredField("particles");
            Field particles = ParticleGroup.class.getDeclaredField("particles");
            groups.setAccessible(true);
            particles.setAccessible(true);
            List<TornLeafParticle> leaves = new ArrayList<>();
            for (Object group : ((Map<?, ?>) groups.get(engine)).values()) {
                for (Object particle : (Queue<?>) particles.get(group)) {
                    if (particle instanceof TornLeafParticle leaf) {
                        leaves.add(leaf);
                    }
                }
            }
            return leaves;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static int colourOf(TornLeafParticle leaf) {
        try {
            return ARGB.colorFromFloat(1.0F, colour(leaf, "rCol"), colour(leaf, "gCol"), colour(leaf, "bCol"));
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
