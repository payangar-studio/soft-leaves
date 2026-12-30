package com.payangar.softleaves.gametest;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Checks on NeoForge that leaves let entities through; the Fabric gametests cover the rest. */
@Mod(FoliageServerGameTest.MOD_ID)
public final class FoliageServerGameTest {
    public static final String MOD_ID = "soft_leaves_gametest";

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, MOD_ID);

    private static final ResourceKey<Consumer<GameTestHelper>> FALLS_THROUGH_LEAVES =
            FUNCTIONS.register("falls_through_leaves", () -> FoliageServerGameTest::fallsThroughLeaves).getKey();

    public FoliageServerGameTest(IEventBus modBus) {
        FUNCTIONS.register(modBus);
        modBus.addListener(FoliageServerGameTest::register);
    }

    private static void fallsThroughLeaves(GameTestHelper helper) {
        BlockPos leaves = new BlockPos(0, 2, 0);
        helper.setBlock(0, 0, 0, Blocks.STONE);
        helper.setBlock(leaves, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(0.5, 4.0, 0.5));
        helper.succeedWhen(() -> helper.assertTrue(
                pig.onGround() && pig.getY() < helper.absolutePos(leaves).getY(), "the pig has not come through"));
    }

    private static void register(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(MOD_ID, "default"));
        event.registerTest(
                Identifier.fromNamespaceAndPath(MOD_ID, "falls_through_leaves"),
                new FunctionGameTestInstance(
                        FALLS_THROUGH_LEAVES,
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
