package com.payangar.softleaves.gametest;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Checks on NeoForge that leaves let entities and arrows through, and a jump out; the Fabric gametests cover the rest. */
@Mod(FoliageServerGameTest.MOD_ID)
public final class FoliageServerGameTest {
    public static final String MOD_ID = "soft_leaves_gametest";

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, MOD_ID);

    private static final List<ResourceKey<Consumer<GameTestHelper>>> TESTS = List.of(
            function("falls_through_leaves", FoliageServerGameTest::fallsThroughLeaves),
            function("jumps_inside_leaves", FoliageServerGameTest::jumpsInsideLeaves),
            function("arrow_goes_through_leaves", FoliageServerGameTest::arrowGoesThroughLeaves));

    public FoliageServerGameTest(IEventBus modBus) {
        FUNCTIONS.register(modBus);
        modBus.addListener(FoliageServerGameTest::register);
    }

    private static void fallsThroughLeaves(GameTestHelper helper) {
        placeLeaves(helper, 2, 2);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(0.5, 4.0, 0.5));
        helper.succeedWhen(() -> helper.assertTrue(
                pig.onGround() && pig.getY() < heightOf(helper, 2), "the pig has not come through"));
    }

    private static void jumpsInsideLeaves(GameTestHelper helper) {
        placeLeaves(helper, 1, 4);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(0.5, 1.0, 0.5));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(pig.onGround(), "the pig has not settled"))
                .thenExecute(() -> pig.setDeltaMovement(0.0, 0.42, 0.0))
                .thenWaitUntil(() ->
                        helper.assertTrue(pig.getY() >= heightOf(helper, 2), "the jump did not rise a block"))
                .thenSucceed();
    }

    private static void arrowGoesThroughLeaves(GameTestHelper helper) {
        placeLeaves(helper, 2, 3);
        Arrow arrow = helper.spawn(EntityTypes.ARROW, new Vec3(0.5, 5.0, 0.5));
        arrow.setDeltaMovement(0.0, -2.0, 0.0);
        helper.succeedWhen(() -> {
            helper.assertTrue(arrow.getY() < heightOf(helper, 2), "the arrow has not come through");
            arrow.discard();
        });
    }

    /** A column of leaves above a stone, from one height to another. */
    private static void placeLeaves(GameTestHelper helper, int from, int to) {
        helper.setBlock(0, 0, 0, Blocks.STONE);
        for (int y = from; y <= to; y++) {
            helper.setBlock(
                    new BlockPos(0, y, 0),
                    Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
    }

    private static int heightOf(GameTestHelper helper, int y) {
        return helper.absolutePos(new BlockPos(0, y, 0)).getY();
    }

    private static ResourceKey<Consumer<GameTestHelper>> function(String name, Consumer<GameTestHelper> test) {
        return FUNCTIONS.register(name, () -> test).getKey();
    }

    private static void register(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(MOD_ID, "default"));
        for (var test : TESTS) {
            event.registerTest(
                    test.identifier(),
                    new FunctionGameTestInstance(
                            test,
                            // Open to the sky: the empty structure is one block high, and otherwise
                            // closed by barriers right above.
                            new TestData<>(
                                    environment,
                                    Level.OVERWORLD,
                                    Identifier.withDefaultNamespace("empty"),
                                    100,
                                    0,
                                    true,
                                    Rotation.NONE,
                                    false,
                                    1,
                                    1,
                                    true,
                                    0)));
        }
    }
}
