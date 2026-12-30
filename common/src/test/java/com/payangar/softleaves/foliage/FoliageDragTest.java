package com.payangar.softleaves.foliage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FoliageDragTest {
    private static final double SPRINT = 0.28;
    private static final double TERMINAL_VELOCITY = 3.92;

    @Test
    void brakesHarderWithSpeed() {
        assertTrue(drag(1.0, false, false, 1.0) > drag(SPRINT, false, false, 1.0));
    }

    @Test
    void neverStopsAFallDead() {
        assertEquals(0.70, drag(TERMINAL_VELOCITY, false, false, 1.0), 1.0E-9);
        assertEquals(0.90, drag(TERMINAL_VELOCITY, true, false, 1.0), 1.0E-9);
    }

    @Test
    void brakesHarderWhenBuried() {
        assertEquals(1.8 * drag(SPRINT, false, false, 1.0), drag(SPRINT, true, false, 1.0), 1.0E-9);
    }

    @Test
    void aDiveKeepsMostOfTheSpeed() {
        assertEquals(0.3 * drag(1.0, true, false, 1.0), drag(1.0, true, true, 1.0), 1.0E-9);
    }

    @Test
    void noResistanceNoDrag() {
        assertEquals(0.0, drag(TERMINAL_VELOCITY, true, false, 0.0));
    }

    @Test
    void theHighestResistanceStillLetsThrough() {
        assertEquals(0.95, drag(TERMINAL_VELOCITY, true, false, 3.0), 1.0E-9);
    }

    private static double drag(double speed, boolean buried, boolean diving, double resistance) {
        return FoliageDrag.of(speed, buried, diving, resistance);
    }
}
