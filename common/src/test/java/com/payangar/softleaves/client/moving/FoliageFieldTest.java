package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.client.moving.FoliageField.Pusher;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FoliageFieldTest {
    private static final float FRAME = 1.0F / 60.0F;
    private static final float RADIUS = 0.3F + FoliageField.MARGIN;
    private static final Vec3 WALK = new Vec3(2.0, 0.0, 0.0);

    private final FoliageField field = new FoliageField();

    @Test
    void foliageLetGoSwingsBackPastItsRestThenSettles() {
        hold(Vec3.ZERO, WALK, 60);
        assertTrue(field.springs().getFirst().open > 0.0F);
        float least = 0.0F;
        int frames = 0;
        while (!field.springs().isEmpty()) {
            least = Math.min(least, field.springs().getFirst().open);
            field.advance(List.of(), FRAME);
            assertTrue(++frames < 120, "foliage still moves after two seconds");
        }
        assertTrue(least < -0.01F, "foliage does not swing past its rest");
    }

    @Test
    void foliageOpensMoreAroundWhatGoesFaster() {
        float still = openingAfter(Vec3.ZERO);
        float walking = openingAfter(WALK);
        float running = openingAfter(WALK.scale(3.0));
        assertTrue(0.0F < still && still < walking && walking < running);
    }

    @Test
    void foliageLeansTheWayTheBodyGoes() {
        hold(Vec3.ZERO, WALK, 60);
        // The same distance ahead and behind: only the lean tells them apart.
        Vector3f ahead = field.displacement(new Vec3(0.4, 0.5, 0.0));
        Vector3f behind = field.displacement(new Vec3(-0.4, 0.5, 0.0));
        assertTrue(ahead.x > 0.0F && behind.x < 0.0F && ahead.x > -behind.x);
    }

    @Test
    void foliageOutOfReachStaysStill() {
        hold(Vec3.ZERO, WALK, 60);
        assertEquals(new Vector3f(), field.displacement(new Vec3(RADIUS + 0.01, 0.5, 0.0)));
    }

    @Test
    void nothingIsPushedFartherThanHalfABlock() {
        for (int i = 0; i < 100; i++) {
            field.strike(new Vec3(i * 0.05, 0.0, 0.0), RADIUS, WALK.scale(30.0), 1.0F);
        }
        hold(Vec3.ZERO, WALK.scale(20.0), 10);
        for (double x = -1.0; x < 6.0; x += 0.05) {
            assertTrue(field.displacement(new Vec3(x, 0.1, 0.1)).length() < 0.5F);
        }
    }

    @Test
    void aStrikeOutlastsWhatStruck() {
        field.strike(Vec3.ZERO, RADIUS, WALK.scale(20.0), 0.5F);
        field.advance(List.of(), FRAME);
        float first = field.springs().getFirst().open;
        field.advance(List.of(), FRAME);
        assertTrue(0.0F < first && first < field.springs().getFirst().open);
    }

    @Test
    void aFullFieldLeavesNoMoreSprings() {
        for (int i = 0; i < 2 * FoliageField.MAX_SPRINGS; i++) {
            field.strike(new Vec3(i, 0.0, 0.0), RADIUS, WALK, 1.0F);
        }
        hold(new Vec3(-10.0, 0.0, 0.0), WALK, 1);
        assertEquals(FoliageField.MAX_SPRINGS, field.springs().size());
    }

    @Test
    void theSpringsOfABodyKeepUpWithASlowFrame() {
        field.advance(List.of(pusher(Vec3.ZERO, WALK)), 0.1F);
        assertTrue(field.springs().getFirst().open < 1.0F, "the spring diverges");
    }

    private float openingAfter(Vec3 speed) {
        field.clear();
        hold(Vec3.ZERO, speed, 60);
        return field.springs().getFirst().open;
    }

    private void hold(Vec3 feet, Vec3 speed, int frames) {
        for (int i = 0; i < frames; i++) {
            field.advance(List.of(pusher(feet, speed)), FRAME);
        }
    }

    private static Pusher pusher(Vec3 feet, Vec3 speed) {
        return new Pusher(feet, 1.8F, RADIUS, speed, (float) speed.length(), 1.0F);
    }
}
