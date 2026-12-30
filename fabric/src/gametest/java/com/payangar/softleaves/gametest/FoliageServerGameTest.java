package com.payangar.softleaves.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Leaves let entities through, brake them, and otherwise stay vanilla's. */
public class FoliageServerGameTest {
    private static final BlockState LEAVES =
            Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

    /** A mob dropped on a canopy reaches the ground, later than one dropped through the air. */
    @GameTest(maxTicks = 200)
    public void aFallIsSlowedNotStopped(GameTestHelper helper) {
        for (int x : new int[] {1, 5}) {
            helper.setBlock(x, 0, 1, Blocks.STONE);
        }
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(1, y, 1), LEAVES);
        }
        Pig inLeaves = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(1.5, 6.0, 1.5));
        Pig inAir = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(5.5, 6.0, 1.5));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(inAir.onGround(), "the pig in the air has not landed"))
                .thenExecute(() -> helper.assertFalse(inLeaves.onGround(), "the canopy did not slow the fall"))
                .thenWaitUntil(() -> helper.assertTrue(inLeaves.onGround(), "the pig in the leaves has not landed"))
                .thenExecute(() -> helper.assertTrue(
                        inLeaves.getY() < helper.absolutePos(new BlockPos(1, 2, 1)).getY(), "the pig rests on the leaves"))
                .thenSucceed();
    }

    /** A mob whose only way is through a hedge takes it. */
    @GameTest(maxTicks = 200)
    public void mobsPathThroughLeaves(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(new BlockPos(x, y, 3), LEAVES);
            }
        }
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3.5, 1.0, 1.5));
        helper.walkTo(pig, new BlockPos(3, 1, 6), 1.0F).thenSucceed();
    }

    /** Vanilla derives the light, the weather and the ambient leaves from the shape without a mover. */
    @GameTest
    public void everyLeavesBlockKeepsItsVanillaShape(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof LeavesBlock) {
                helper.setBlock(pos, block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                helper.assertTrue(
                        helper.getBlockState(pos).isCollisionShapeFullBlock(helper.getLevel(), helper.absolutePos(pos)),
                        block + " lost its full shape");
            }
        }
        helper.succeed();
    }
}
