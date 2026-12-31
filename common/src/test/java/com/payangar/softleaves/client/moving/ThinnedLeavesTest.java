package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThinnedLeavesTest {
    private static final int SIZE = 16;

    @Test
    void pixelsVanishOneAfterTheOtherAndNeverComeBack() {
        for (int step = 1; step <= ThinnedLeaves.STEPS; step++) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    assertTrue(
                            !ThinnedLeaves.isLeft(x, y, step - 1) || ThinnedLeaves.isLeft(x, y, step),
                            "pixel " + x + ", " + y + " is gone at step " + step);
                }
            }
        }
    }

    @Test
    void eachStepLeavesItsShareOfThePixels() {
        for (int step = 0; step <= ThinnedLeaves.STEPS; step++) {
            int left = 0;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    left += ThinnedLeaves.isLeft(x, y, step) ? 1 : 0;
                }
            }
            assertEquals((double) step / ThinnedLeaves.STEPS, (double) left / (SIZE * SIZE), 0.06, "step " + step);
        }
    }
}
