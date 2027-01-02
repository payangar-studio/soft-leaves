package com.payangar.softleaves.gametest;

import com.mojang.authlib.GameProfile;
import com.payangar.softleaves.foliage.FoliageShedding;
import com.payangar.softleaves.foliage.FoliageShedding.Leaf;
import com.payangar.softleaves.foliage.TornLeaf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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

    /** Deep foliage lets a body down at a few blocks per second, and a dive through far faster. */
    @GameTest(maxTicks = 200)
    public void deepFoliageLetsAFallThrough(GameTestHelper helper) {
        for (int x : new int[] {1, 5}) {
            helper.setBlock(x, 0, 1, Blocks.STONE);
            for (int y = 1; y <= 7; y++) {
                helper.setBlock(new BlockPos(x, y, 1), LEAVES);
            }
        }
        Pig falling = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(1.5, 6.0, 1.5));
        Pig diving = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(5.5, 6.0, 1.5));
        diving.setShiftKeyDown(true);
        long start = helper.getTick();
        long[] landed = new long[2];
        helper.onEachTick(() -> {
            landed[0] = landed[0] == 0 && falling.onGround() ? helper.getTick() - start : landed[0];
            landed[1] = landed[1] == 0 && diving.onGround() ? helper.getTick() - start : landed[1];
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(landed[0] > 0 && landed[1] > 0, "a pig has not landed"))
                .thenExecute(() -> {
                    String ticks = landed[0] + " ticks falling, " + landed[1] + " diving";
                    helper.assertTrue(landed[0] >= 25 && landed[0] <= 50, ticks);
                    helper.assertTrue(landed[1] * 2 <= landed[0], ticks);
                })
                .thenSucceed();
    }

    /** Three blocks of leaves take the harm out of a fall of ten, though they let it through. */
    @GameTest(maxTicks = 100)
    public void aCanopySoftensALanding(GameTestHelper helper) {
        helper.setBlock(1, 0, 1, Blocks.STONE);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(1, y, 1), LEAVES);
        }
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(1.5, 4.5, 1.5));
        pig.fallDistance = 10.0;
        pig.setDeltaMovement(0.0, -1.2, 0.0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(pig.onGround(), "the pig has not landed"))
                .thenExecute(() -> helper.assertTrue(
                        pig.getHealth() == pig.getMaxHealth(), "hurt: " + pig.getHealth() + " left"))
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
        BlockPos target = new BlockPos(3, 1, 6);
        helper.walkTo(pig, target, 1.0F)
                .thenWaitUntil(() -> helper.assertEntityPresent(EntityTypes.PIG, target))
                .thenSucceed();
    }

    /** A mob walks through deep foliage with its feet on the ground: it has nothing to jump over. */
    @GameTest(maxTicks = 300)
    public void mobsDoNotJumpInsideLeaves(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 3 && z >= 2 && z <= 5; y++) {
                    helper.setBlock(new BlockPos(x, y, z), LEAVES);
                }
            }
        }
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3.5, 1.0, 0.5));
        double ground = helper.absoluteVec(new Vec3(3.5, 1.0, 0.5)).y;
        double[] highest = {0.0};
        helper.onEachTick(() -> highest[0] = Math.max(highest[0], pig.getY() - ground));
        BlockPos target = new BlockPos(3, 1, 7);
        helper.walkTo(pig, target, 1.0F)
                .thenWaitUntil(() -> helper.assertEntityPresent(EntityTypes.PIG, target))
                .thenExecute(() -> helper.assertTrue(highest[0] < 0.1, "the pig rose by " + highest[0]))
                .thenSucceed();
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

    /** A jump from inside foliage rises a block, enough to climb out. */
    @GameTest(maxTicks = 100)
    public void aJumpInsideLeavesClimbsABlock(GameTestHelper helper) {
        helper.setBlock(1, 0, 1, Blocks.STONE);
        for (int y = 1; y <= 4; y++) {
            helper.setBlock(new BlockPos(1, y, 1), LEAVES);
        }
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(1.5, 1.0, 1.5));
        double ground = helper.absolutePos(new BlockPos(1, 1, 1)).getY();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(pig.onGround(), "the pig has not settled"))
                .thenExecute(() -> pig.setDeltaMovement(0.0, 0.42, 0.0))
                .thenWaitUntil(() -> helper.assertTrue(pig.getY() >= ground + 1.0, "the jump did not rise a block"))
                .thenSucceed();
    }

    /** Oak leaves have the sounds of grass, which would pass for footsteps. */
    @GameTest(maxTicks = 200)
    public void leavesWithTheSoundsOfGrassRustleAsLeaves(GameTestHelper helper) {
        movingThrough(helper, Blocks.OAK_LEAVES, "block.cherry_leaves.");
    }

    @GameTest(maxTicks = 200)
    public void leavesWithTheirOwnSoundsKeepThem(GameTestHelper helper) {
        movingThrough(helper, Blocks.AZALEA_LEAVES, "block.azalea_leaves.");
    }

    /** What a player next to a pig that stirs in leaves hears of them. */
    private static void movingThrough(GameTestHelper helper, Block leaves, String expected) {
        for (int y = 1; y <= 4; y++) {
            helper.setBlock(
                    new BlockPos(1, y, 1), leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        }
        BlockPos middle = helper.absolutePos(new BlockPos(1, 2, 1));
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(1.5, 2.0, 1.5));
        List<String> heard = new ArrayList<>();
        ServerPlayer listener = playerAt(helper, Vec3.atBottomCenterOf(middle).add(3.0, 2.0, 0.0), packet -> {
            if (packet instanceof ClientboundSoundPacket sound
                    && sound.getSource() == SoundSource.BLOCKS
                    && middle.distToCenterSqr(sound.getX(), sound.getY(), sound.getZ()) < 9.0) {
                heard.add(sound.getSound().value().location().getPath());
            }
        });
        helper.onEachTick(() -> pig.setDeltaMovement(0.0, pig.getY() > middle.getY() ? -0.4 : 0.4, 0.0));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(heard.size() >= 5, "only " + heard + " heard"))
                .thenExecute(() -> {
                    helper.getLevel().getServer().getPlayerList().remove(listener);
                    helper.assertTrue(
                            heard.stream().allMatch(sound -> sound.startsWith(expected)), "heard " + heard);
                })
                .thenSucceed();
    }

    /** A player whose client is this test. */
    private static ServerPlayer playerAt(GameTestHelper helper, Vec3 pos, Consumer<Packet<?>> received) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "listener"), false);
        ServerPlayer player =
                new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setNoGravity(true);
        player.snapTo(pos);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player, cookie) {
            @Override
            public void send(Packet<?> packet) {
                received.accept(packet);
            }
        };
        return player;
    }

    /** Leaves torn off leave the bush, whatever the way the body goes through its faces. */
    @GameTest
    public void leavesAreShedOutwards(GameTestHelper helper) {
        BlockPos bush = new BlockPos(3, 3, 3);
        helper.setBlock(bush, LEAVES);
        AABB block = new AABB(helper.absolutePos(bush));
        for (Direction way : Direction.values()) {
            // In through a face, then out of the opposite one.
            for (double offset : new double[] {-0.7, 0.7}) {
                Vec3 movement = way.getUnitVec3().scale(0.4);
                AABB body = AABB.ofSize(
                        block.getCenter().add(way.getUnitVec3().scale(offset)), 0.6, 0.6, 0.6);
                List<Leaf> leaves = shedOften(helper, body, movement);
                helper.assertFalse(leaves.isEmpty(), "no leaf shed going " + way);
                for (Leaf leaf : leaves) {
                    helper.assertFalse(block.contains(leaf.position()), "a leaf was born inside, going " + way);
                    Vec3 later = leaf.position().add(leaf.velocity().scale(10.0));
                    helper.assertTrue(
                            block.clip(leaf.position(), later).isEmpty(),
                            "a leaf flew inwards, going " + way);
                }
            }
        }
        helper.succeed();
    }

    /** The server moves a player ahead of what their client told: leaves come off where the client went. */
    @GameTest
    public void aPlayerShedsLeavesWhereTheirMovementEnds(GameTestHelper helper) {
        BlockPos bush = new BlockPos(3, 3, 3);
        // Only its top is open where the player falls.
        for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 4, 3, 4)) {
            helper.setBlock(pos, LEAVES);
        }
        Vec3 top = Vec3.atBottomCenterOf(helper.absolutePos(bush.above()));
        // The mock player of the game does not follow a client.
        Player player = new Player(helper.getLevel(), new GameProfile(UUID.randomUUID(), "player")) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }
        };
        Vec3 fall = new Vec3(0.0, -0.3, 0.0);
        // They told they went through the top of the leaves, and the server has them deeper already.
        player.setPos(top.add(0.0, -0.1, 0.0));
        player.setOldPosAndRot();
        player.setPos(top.add(0.0, -0.5, 0.0));
        helper.assertFalse(
                shedOften(helper, FoliageShedding.tearingBodyOf(player), fall).isEmpty(),
                "no leaf came off as the player went in");
        // They told they are still above.
        player.setPos(top.add(0.0, 0.1, 0.0));
        player.setOldPosAndRot();
        player.setPos(top.add(0.0, -0.2, 0.0));
        helper.assertTrue(
                shedOften(helper, FoliageShedding.tearingBodyOf(player), fall).isEmpty(),
                "leaves came off before the player went in");
        helper.succeed();
    }

    /** The network may bring two movements of a player in one tick of the server, then none in the next. */
    @GameTest
    public void aPlayerShedsLeavesHoweverLateTheirMovementsCome(GameTestHelper helper) {
        Vec3 top = canopy(helper);
        List<Packet<?>> leaves = new ArrayList<>();
        ServerPlayer player = playerShedding(helper, top.add(0.0, 0.3, 0.0), leaves);
        tick(player);
        helper.assertTrue(leaves.isEmpty(), "leaves came off before the player went in");

        moveTo(player, top.add(0.0, -0.1, 0.0));
        moveTo(player, top.add(0.0, -0.5, 0.0));
        tick(player);
        int shed = leaves.size();
        tick(player);
        int shedAgain = leaves.size() - shed;
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.assertTrue(shed > 0, "no leaf came off as two movements came at once");
        helper.assertTrue(shedAgain == 0, "leaves came off again as no movement came");
        helper.succeed();
    }

    /** A whole jump on the spot may come in one tick of the server: it ends where it starts. */
    @GameTest
    public void aPlayerShedsLeavesWhenTheyComeBackInOneTick(GameTestHelper helper) {
        Vec3 top = canopy(helper);
        List<Packet<?>> leaves = new ArrayList<>();
        ServerPlayer player = playerShedding(helper, top.add(0.0, -0.5, 0.0), leaves);
        tick(player);
        leaves.clear();

        moveTo(player, top.add(0.0, 0.3, 0.0));
        moveTo(player, top.add(0.0, -0.5, 0.0));
        tick(player);
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.assertTrue(!leaves.isEmpty(), "no leaf came off a jump that came at once");
        helper.succeed();
    }

    /** However many movements the network brings at once, those nearby get the leaves of one. */
    @GameTest
    public void manyMovementsAtOnceShedNoMoreThanOne(GameTestHelper helper) {
        Vec3 top = canopy(helper);
        List<Packet<?>> leaves = new ArrayList<>();
        ServerPlayer player = playerShedding(helper, top.add(0.0, 0.5, 0.0), leaves);
        tick(player);
        leaves.clear();

        for (int i = 0; i < 20; i++) {
            moveTo(player, top.add(0.0, i % 2 == 0 ? -1.0 : 0.5, 0.0));
        }
        tick(player);
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.assertTrue(!leaves.isEmpty(), "no leaf came off");
        // The most a movement sheds is 84, give or take the rounding.
        helper.assertTrue(leaves.size() < 120, leaves.size() + " leaves came off in a tick");
        helper.succeed();
    }

    /** The server may carry a player into foliage before the movement that enters it comes. */
    @GameTest
    public void aPlayerCrashesIntoLeavesHoweverLateTheirMovementComes(GameTestHelper helper) {
        Vec3 top = canopy(helper);
        List<String> heard = new ArrayList<>();
        ServerPlayer player = playerAt(helper, top.add(0.0, 1.0, 0.0), packet -> {
            if (packet instanceof ClientboundSoundPacket sound && sound.getSource() == SoundSource.BLOCKS) {
                heard.add(sound.getSound().value().location().getPath());
            }
        });
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        moveTo(player, top.add(0.0, 0.2, 0.0));
        tick(player);
        heard.clear();

        player.setDeltaMovement(0.0, -0.8, 0.0);
        tick(player);
        moveTo(player, top.add(0.0, -0.6, 0.0));
        tick(player);
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.assertTrue(heard.contains("block.cherry_leaves.break"), "no crash in " + heard);
        helper.succeed();
    }

    /** What carries a player moves them: nothing tells their own movements. */
    @GameTest
    public void aPlayerShedsLeavesAsTheyRide(GameTestHelper helper) {
        Vec3 top = canopy(helper);
        List<Packet<?>> leaves = new ArrayList<>();
        ServerPlayer player = playerShedding(helper, top, leaves);
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(3.5, 3.0, 3.5));
        player.startRiding(pig, true, false);
        pig.positionRider(player);
        pig.setDeltaMovement(0.4, 0.0, 0.0);
        // One movement may shed none: how many is random.
        for (int i = 0; i < 100; i++) {
            tick(player);
        }
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.assertTrue(!leaves.isEmpty(), "no leaf came off around a rider");
        helper.succeed();
    }

    /** Leaves two blocks deep, and the middle of their top. */
    private static Vec3 canopy(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 4, 3, 4)) {
            helper.setBlock(pos, LEAVES);
        }
        return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 4, 3)));
    }

    /** A player who can move, and the leaves torn off around them. */
    private static ServerPlayer playerShedding(GameTestHelper helper, Vec3 pos, List<Packet<?>> leaves) {
        ServerPlayer player = playerAt(helper, pos, packet -> {
            if (packet instanceof ClientboundLevelParticlesPacket particles
                    && particles.getParticle().getType() == TornLeaf.TYPE) {
                leaves.add(packet);
            }
        });
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    /** A tick of the client of a player. */
    private static void moveTo(ServerPlayer player, Vec3 pos) {
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(pos, false, false));
        player.connection.handleClientTickEnd(ServerboundClientTickEndPacket.INSTANCE);
    }

    /** A tick of the server for a player. */
    private static void tick(ServerPlayer player) {
        player.setOldPosAndRot();
        player.tickCount++;
        player.connection.tick();
    }

    /** With no face open to the air, leaves have nowhere to fly. */
    @GameTest
    public void enclosedLeavesShedNothing(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 5, 5, 5)) {
            helper.setBlock(pos, LEAVES);
        }
        AABB body = AABB.ofSize(helper.absoluteVec(new Vec3(3.5, 3.5, 3.5)), 0.6, 0.6, 0.6);
        helper.assertTrue(
                shedOften(helper, body, new Vec3(0.9, 0.0, 0.0)).isEmpty(), "leaves flew inside the bush");
        helper.succeed();
    }

    /** The harder the contact, the more leaves, and the further they are thrown. */
    @GameTest
    public void leavesFollowTheSpeedOfTheContact(GameTestHelper helper) {
        BlockPos bush = new BlockPos(3, 3, 3);
        helper.setBlock(bush, LEAVES);
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(bush));
        int fewer = 0;
        double slower = 0.0;
        for (double speed : new double[] {0.07, 0.22, 0.6}) {
            // The front of the body is just past the face, at every speed.
            AABB body = AABB.ofSize(center.add(-0.75, 0.0, 0.0), 0.6, 0.6, 0.6);
            List<Leaf> leaves = shedOften(helper, body, new Vec3(speed, 0.0, 0.0));
            double throwSpeed = leaves.stream()
                    .mapToDouble(leaf -> leaf.velocity().length())
                    .average()
                    .orElse(0.0);
            helper.assertTrue(leaves.size() > fewer, "no more leaves at " + speed);
            helper.assertTrue(throwSpeed > slower, "leaves not thrown harder at " + speed);
            fewer = leaves.size();
            slower = throwSpeed;
        }
        helper.succeed();
    }

    /** What enters tears leaves off by its size, however fast: an arrow far fewer than a player. */
    @GameTest
    public void anArrowShedsFewLeavesWhereItEnters(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 6, 4, 6)) {
            helper.setBlock(pos, LEAVES);
        }
        Vec3 movement = new Vec3(2.0, -0.4, 2.0);
        Arrow arrow = helper.spawn(EntityTypes.ARROW, new Vec3(3.6, 2.5, 4.4));
        arrow.setNoGravity(true);
        List<Leaf> leaves = shedOften(helper, FoliageShedding.bodyOf(arrow), movement);
        arrow.discard();
        double shot = leaves.size() / 200.0;
        helper.assertTrue(shot >= 5.0 && shot <= 12.0, "an arrow sheds " + shot + " leaves");
        for (Leaf leaf : leaves) {
            helper.assertTrue(
                    leaf.velocity().dot(movement) < 0.0, "a leaf did not burst back along the way: " + leaf.velocity());
        }
        helper.succeed();
    }

    /** The faster an arrow, the more foliage it goes through, slowing down on the way. */
    @GameTest(maxTicks = 60)
    public void aFastArrowGoesThroughMoreFoliage(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 2, 1, 7, 7, 7)) {
            helper.setBlock(pos, LEAVES);
        }
        Vec3 start = new Vec3(0.0, 6.5, 0.5);
        Arrow fast = shoot(helper, start.add(2.5, 0.0, 0.0), 3.0);
        Arrow slow = shoot(helper, start.add(5.5, 0.0, 0.0), 1.0);
        double from = helper.absoluteVec(start).z;
        helper.runAfterDelay(1, () -> helper.assertTrue(
                fast.getDeltaMovement().z > 1.5, "the first leaves stop an arrow: " + fast.getDeltaMovement()));
        helper.runAfterDelay(20, () -> {
            double far = fast.getZ() - from;
            double near = slow.getZ() - from;
            helper.assertTrue(far > 6.0, "a fast arrow is stuck after " + far + " blocks");
            helper.assertTrue(near < far / 2.0, "a slow arrow goes as far: " + near + " blocks against " + far);
            fast.discard();
            slow.discard();
            helper.succeed();
        });
    }

    /** Foliage slows an arrow along its way: shot upwards, it does not end up climbing. */
    @GameTest
    public void anArrowKeepsItsDirection(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 5, 6, 7)) {
            helper.setBlock(pos, LEAVES);
        }
        Vec3 shot = new Vec3(0.0, 0.4, 2.0);
        Arrow arrow = helper.spawn(EntityTypes.ARROW, new Vec3(3.5, 3.0, 0.8));
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(shot);
        helper.runAfterDelay(4, () -> {
            Vec3 left = arrow.getDeltaMovement();
            arrow.discard();
            helper.assertTrue(left.length() < shot.length() / 2.0, "the leaves did not slow the arrow: " + left);
            helper.assertTrue(
                    left.normalize().dot(shot.normalize()) > 0.999, "the leaves turned the arrow from " + shot + " to " + left);
            helper.succeed();
        });
    }

    /** Where a body enters, leaves burst back along its way, however slanted; where it comes out, they follow it. */
    @GameTest
    public void leavesKeepToTheWayOfTheBody(GameTestHelper helper) {
        // A hedge one block thick, wide enough for the body to meet nothing but its two sides.
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 3, 7, 5, 3)) {
            helper.setBlock(pos, LEAVES);
        }
        for (double speed : new double[] {0.2, 1.0, 2.5}) {
            for (double degrees : new double[] {30.0, 45.0, 60.0}) {
                double angle = Math.toRadians(degrees);
                Vec3 movement = new Vec3(Math.sin(angle), 0.0, Math.cos(angle)).scale(speed);
                for (boolean entering : new boolean[] {true, false}) {
                    // The front of the body is just past the side.
                    AABB body = AABB.ofSize(
                            helper.absoluteVec(new Vec3(4.0, 3.5, entering ? 2.75 : 3.75)), 0.6, 0.6, 0.6);
                    int side = helper.absolutePos(new BlockPos(0, 0, 3)).getZ() + (entering ? 0 : 1);
                    Vec3 mean = shedOften(helper, body, movement).stream()
                            .filter(leaf -> Math.abs(leaf.position().z - side) < 0.2)
                            .map(leaf -> leaf.velocity().multiply(1.0, 0.0, 1.0))
                            .reduce(Vec3.ZERO, Vec3::add)
                            .normalize();
                    Vec3 expected = movement.normalize().scale(entering ? -1.0 : 1.0);
                    helper.assertTrue(
                            mean.dot(expected) > 0.95,
                            (entering ? "entering" : "leaving") + " at " + degrees + " degrees and " + speed
                                    + ", leaves fly to " + mean + " instead of " + expected);
                }
            }
        }
        helper.succeed();
    }

    /** Foliage has slowed a body down by the time it comes out from below: leaves fall with it all the same. */
    @GameTest
    public void leavesFallFromUnderneath(GameTestHelper helper) {
        BlockPos bush = new BlockPos(3, 4, 3);
        helper.setBlock(bush, LEAVES);
        Vec3 slow = new Vec3(0.0, -0.06, 0.0);
        // The feet are just past the lower side.
        AABB body = AABB.ofSize(helper.absoluteVec(new Vec3(3.5, 4.87, 3.5)), 0.6, 1.8, 0.6);
        List<Leaf> leaves = shedOften(helper, body, slow);
        double bottom = helper.absolutePos(bush).getY();
        double fallen = leaves.stream().filter(leaf -> leaf.position().y < bottom).count() / 200.0;
        helper.assertTrue(fallen >= 3.0 && fallen <= 8.0, fallen + " leaves fall from underneath");
        helper.succeed();
    }

    /** A body that sneaks slips between the leaves. */
    @GameTest
    public void sneakingTearsFewerLeavesOff(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 5, 2, 5)) {
            helper.setBlock(pos, LEAVES);
        }
        Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new Vec3(4.0, 2.9, 4.0));
        Vec3 fall = new Vec3(0.0, -0.6, 0.0);
        int upright = shedOften(helper, FoliageShedding.tearingBodyOf(pig), fall).size();
        pig.setShiftKeyDown(true);
        int sneaking = shedOften(helper, FoliageShedding.tearingBodyOf(pig), fall).size();
        pig.discard();
        helper.assertTrue(
                sneaking > 0 && sneaking < upright / 2, sneaking + " leaves sneaking, against " + upright);
        helper.succeed();
    }

    /** However many leaves a crash calls for, they come from everywhere the body goes through. */
    @GameTest
    public void aCrashShedsLeavesAllAround(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(3, 3, 3, 4, 3, 4)) {
            helper.setBlock(pos, LEAVES);
        }
        AABB body = AABB.ofSize(helper.absoluteVec(new Vec3(4.0, 4.0, 4.0)), 1.4, 1.4, 1.4);
        List<Leaf> leaves = shedOften(helper, body, new Vec3(0.0, -1.5, 0.0));
        Map<BlockPos, Long> bySource =
                leaves.stream().collect(Collectors.groupingBy(Leaf::source, Collectors.counting()));
        helper.assertTrue(
                bySource.size() == 4 && Collections.min(bySource.values()) > Collections.max(bySource.values()) / 2,
                "the leaves come from one side: " + bySource);
        helper.succeed();
    }

    private static Arrow shoot(GameTestHelper helper, Vec3 at, double speed) {
        Arrow arrow = helper.spawn(EntityTypes.ARROW, at);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0.0, 0.0, speed);
        return arrow;
    }

    /** The same movement many times over, to average the randomness out. */
    private static List<Leaf> shedOften(GameTestHelper helper, AABB body, Vec3 movement) {
        RandomSource random = RandomSource.create(1);
        List<Leaf> leaves = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            leaves.addAll(FoliageShedding.shed(helper.getLevel(), body, List.of(movement), random));
        }
        return leaves;
    }
}
