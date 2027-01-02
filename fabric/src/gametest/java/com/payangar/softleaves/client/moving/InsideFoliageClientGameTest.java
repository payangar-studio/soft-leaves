package com.payangar.softleaves.client.moving;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.Shots;
import com.payangar.softleaves.client.inside.EyesInFoliage;
import java.awt.image.BufferedImage;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;

/** The head in a tree: whole leaves around the eyes, and leaves of that tree at the edges of the screen. */
public class InsideFoliageClientGameTest implements FabricClientGameTest {
    private static final int SHADE = 8;

    /** Of the screen, which leaves never cover. */
    private static final double CLEAR = 0.4;

    /** How many pixels may change between two screenshots of leaves that come to rest: far fewer than a leaf covers. */
    private static final int AT_REST = 10;

    /** How many pixels may differ between leaves in the mesh and out of it: Sodium rounds its vertices. */
    private static final int FEW = 200;

    /** From the eyes of a standing player to leaves two blocks above the ground. */
    private static final float UNDER = 0.38F;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            run(
                    "gamerule send_command_feedback false",
                    "gamerule spawn_mobs false",
                    "gamerule random_tick_speed 0",
                    "gamerule advance_time false",
                    "time set noon",
                    "fill -10 98 -10 10 98 14 stone",
                    "fill -10 99 -10 10 110 14 air",
                    "tp @p 0.5 99 0.5 0 0");
            settle();
            int lit = lightOfThePlayer();

            fill("oak_leaves");
            check(lightOfThePlayer() < lit, "the player is not in the shade of the tree");
            theLeavesAroundTheEyesOpen();
            BufferedImage oak = leavesHoldToTheEdges("oak");
            fill("cherry_leaves");
            BufferedImage cherry = leavesHoldToTheEdges("cherry");
            int pink = pink(cherry);
            check(pink > 10 * (1 + pink(oak)), pink + " pink pixels in a cherry tree, " + pink(oak) + " in an oak");

            theWayInOnlyGoesDarker("oak");
            theWayInOnlyGoesDarker("cherry");
            theBodyIsSeenThroughFoliage();
            leavesNotEnteredDoNotChange();
        }
    }

    private void theLeavesAroundTheEyesOpen() {
        BlockPos head = BlockPos.containing(0.5, 100.6, 0.5);
        check(
                context.computeOnClient(client -> MovingLeaves.INSTANCE.isOutOfMesh(head)
                        && EyesInFoliage.INSTANCE.entered() > 0.9F),
                "no leaves open around the eyes");
    }

    private BufferedImage leavesHoldToTheEdges(String tree) {
        BufferedImage with = Shots.take(context, "inside_" + tree);
        setting(false);
        BufferedImage without = Shots.take(context, "inside_" + tree + "_clear_screen");
        setting(true);
        int covered = Shots.differences(SHADE, with, without);
        check(covered > area(with) / 10, tree + ": leaves cover " + covered + " pixels");
        int middle = Shots.differences(SHADE, Shots.middle(with, CLEAR), Shots.middle(without, CLEAR));
        check(middle <= AT_REST, tree + ": leaves cover " + middle + " pixels of the middle");
        return with;
    }

    /**
     * The view never goes dark for a moment, to light up again once in. What is right before the eyes lights up
     * a little as it comes closer.
     */
    private void theWayInOnlyGoesDarker(String tree) {
        fill(tree + "_leaves");
        run("fill -1 99 -8 1 99 -5 stone");
        setting(false);
        double last = Double.MAX_VALUE;
        // From two blocks before the tree, whose side is at -4.
        for (double z : new double[] {-6.0, -4.3, -4.05, -3.7, -2.0}) {
            run("tp @p 0.5 100 " + z + " 0 0");
            settle();
            double brightness = brightness(Shots.middle(Shots.take(context, "entering_" + tree + "_" + z), 0.5));
            check(brightness < 1.2 * last, tree + ": brighter at " + z + ", from " + last + " to " + brightness);
            last = brightness;
        }
        setting(true);
    }

    private static double brightness(BufferedImage image) {
        double sum = 0.0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getRGB(x, y);
                sum += (color >> 16 & 0xFF) + (color >> 8 & 0xFF) + (color & 0xFF);
            }
        }
        return sum / 3.0 / area(image);
    }

    private void theBodyIsSeenThroughFoliage() {
        run("fill -10 99 -10 10 110 14 air", "tp @p 0.5 99 0.5 0 0");
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        settle();
        BufferedImage open = Shots.take(context, "third_person_open_air");
        // The camera is 4 blocks behind the player, right outside a hedge that hides them.
        run("fill -3 99 -3 3 103 -2 oak_leaves[persistent=true]");
        settle();
        float outside = opening(new BlockPos(0, 100, -2));
        check(outside == 0.0F, "the hedge opens by " + outside + " before the camera is in");
        // In a hedge between them, and another one behind the player.
        run(
                "fill -3 99 -5 3 103 -4 oak_leaves[persistent=true]",
                "fill -3 99 4 3 103 5 oak_leaves[persistent=true]");
        settle();
        float before = opening(new BlockPos(0, 100, -2));
        float behind = opening(new BlockPos(0, 100, 4));
        check(before > 0.5F, "the hedge before the player opens by " + before);
        check(behind == 0.0F, "the hedge behind the player opens by " + behind);
        BufferedImage hedge = Shots.take(context, "third_person_hedge");
        // The body is in the middle, a tenth of the screen wide: what is left of the leaves is around it.
        BufferedImage expected = Shots.middle(open, 0.06);
        int hidden = Shots.differences(SHADE, expected, Shots.middle(hedge, 0.06));
        check(hidden < area(expected) / 5, "leaves hide " + hidden + " of " + area(expected) + " pixels of the body");
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** Neither those across a gap of air, whatever the ones behind the eyes, nor those passed under. */
    private void leavesNotEnteredDoNotChange() {
        // Lit the same with the leaves behind and without, and moved by nothing.
        run(
                "fill -10 98 -10 10 110 14 stone hollow",
                "effect give @p night_vision infinite 0 true",
                "fill -4 99 2 4 105 5 oak_leaves[persistent=true]",
                "tp @p 0.5 99 1.1 0 0");
        context.runOnClient(client -> {
            ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.MOVING_FOLIAGE, false);
            // The hand and the vignette follow the shade of the leaves behind.
            client.options.hideGui = !client.options.hideGui;
        });
        settle();
        BufferedImage alone = Shots.take(context, "gap_alone");
        run("fill -4 99 -4 4 105 0 oak_leaves[persistent=true]");
        settle();
        int changed = Shots.differences(SHADE, alone, Shots.take(context, "gap_leaves_behind"));

        run(
                "fill -4 99 -4 4 105 5 air",
                "fill -4 101 -4 4 103 4 oak_leaves[persistent=true]",
                "tp @p 0.5 99 0.5 0 -90");
        settle();
        Shots.take(context, "under_leaves");
        float whole = context.computeOnClient(client -> EyesInFoliage.INSTANCE.wholeFrom(false));
        float glow = context.computeOnClient(client -> EyesInFoliage.INSTANCE.glow());
        context.runOnClient(client -> {
            ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.MOVING_FOLIAGE, true);
            client.options.hideGui = !client.options.hideGui;
        });
        check(
                changed <= FEW && whole < UNDER && glow == 0.0F,
                changed + " pixels change across a gap; under leaves, whole from " + whole + " and glow " + glow);
    }

    private float opening(BlockPos pos) {
        return context.computeOnClient(client -> MovingLeaves.INSTANCE.sight.opening(pos.asLong()));
    }

    private int lightOfThePlayer() {
        return context.computeOnClient(
                client -> client.getEntityRenderDispatcher().getPackedLightCoords(client.player, 1.0F) >>> 16);
    }

    /** A tree of 9 blocks across around the player. */
    private void fill(String leaves) {
        run("fill -4 99 -4 4 105 4 " + leaves + "[persistent=true]");
        settle();
    }

    private void setting(boolean shown) {
        context.runOnClient(
                client -> ClientEntrypoint.SETTINGS.values().set(CommonEntrypoint.LEAVES_ON_SCREEN, shown));
        context.waitTick();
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

    private static int pink(BufferedImage image) {
        int pink = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getRGB(x, y);
                int green = color >> 8 & 0xFF;
                pink += (color >> 16 & 0xFF) > green + 20 && (color & 0xFF) > green ? 1 : 0;
            }
        }
        return pink;
    }

    private static int area(BufferedImage image) {
        return image.getWidth() * image.getHeight();
    }

    private static void check(boolean condition, String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
