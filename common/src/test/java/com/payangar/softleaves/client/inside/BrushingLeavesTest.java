package com.payangar.softleaves.client.inside;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

/** The eyes look along -z, and go there. */
class BrushingLeavesTest {
    private static final Quaternionf AHEAD = new Quaternionf();
    private static final float ASPECT = 16.0F / 9.0F;
    private static final double RUN = 4.0;
    private static final double FRAME = 1.0 / 60.0;

    private final BrushingLeaves brushing = new BrushingLeaves(RandomSource.create(1L));
    private final Set<BrushingLeaves.Leaf> come = Collections.newSetFromMap(new IdentityHashMap<>());
    private Vec3 eyes = Vec3.ZERO;

    @Test
    void asManyComeForEachBlockWhateverTheFrameRate() {
        int slow = comeIn(1.0 / 30.0);
        int fast = comeIn(1.0 / 240.0);
        assertTrue(slow > 100, slow + " leaves");
        assertEquals(1.0, (double) fast / slow, 0.1, slow + " leaves at 30 frames per second, " + fast + " at 240");
    }

    private int comeIn(double frame) {
        move(RUN, 1.0, frame);
        come.clear();
        come.addAll(brushing.leaves);
        int before = come.size();
        move(RUN, 2.0, frame);
        return come.size() - before;
    }

    @Test
    void noneGoesFasterOnceTheEyesSlowDown() {
        move(RUN, 1.0, FRAME);
        float flow = brushing.flow;
        for (double speed = RUN; speed > 0.0; speed -= 0.2) {
            frame(speed, FRAME);
            assertTrue(brushing.flow <= flow + 1.0E-4F, "from " + flow + " to " + brushing.flow);
            flow = brushing.flow;
        }
    }

    @Test
    void someFallWhenTheEyesStopAndNoneStays() {
        move(RUN, 1.0, FRAME);
        move(0.0, 0.5, FRAME);
        long falling = brushing.leaves.size();
        assertTrue(falling > 0 && falling <= BrushingLeaves.MOST_FALLING, falling + " leaves fall");
        assertTrue(brushing.leaves.stream().noneMatch(BrushingLeaves.Leaf::isPassing));
        move(0.0, 2.5, FRAME);
        assertTrue(brushing.isEmpty(), brushing.leaves.size() + " leaves are left");
    }

    @Test
    void noneIsInTheMiddleWhilePassing() {
        for (int i = 0; i < 120; i++) {
            frame(RUN, FRAME);
            brushing.show(eyes, AHEAD, ASPECT, leaf -> {
                float outwards = Mth.length(leaf.x() / ASPECT, leaf.y());
                assertTrue(outwards >= 0.5F, "a leaf at " + leaf.x() + ", " + leaf.y());
            });
        }
    }

    @Test
    void aTeleportBringsNone() {
        move(RUN, 1.0, FRAME);
        eyes = eyes.add(100.0, 0.0, 0.0);
        frame(0.0, FRAME);
        assertTrue(brushing.isEmpty());
    }

    private void move(double speed, double seconds, double frame) {
        for (int i = 0; i < Math.round(seconds / frame); i++) {
            frame(speed, frame);
        }
    }

    private void frame(double speed, double seconds) {
        eyes = eyes.add(0.0, 0.0, -speed * seconds);
        brushing.advance(eyes, AHEAD, ASPECT, 1.0F, (float) seconds);
        brushing.show(eyes, AHEAD, ASPECT, leaf -> {});
        come.addAll(brushing.leaves);
    }
}
