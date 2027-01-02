package com.payangar.softleaves.foliage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FoliageDragTest {
    @Test
    void whatOnlyReachesFoliageAtTheEndIsBarelyBraked() {
        double whole = drag(1.0, false, false, 1.0);
        double quarter = drag(0.25, false, false, 1.0);
        assertTrue(quarter > 0.0 && quarter < whole / 2.0);
        assertEquals(1.0 - whole, Math.pow(1.0 - quarter, 4.0), 1.0E-9);
    }

    @Test
    void brakesHarderWhenBuried() {
        assertEquals(1.8 * drag(1.0, false, false, 1.0), drag(1.0, true, false, 1.0), 1.0E-9);
    }

    @Test
    void aDiveKeepsMostOfTheSpeed() {
        assertEquals(0.3 * drag(1.0, true, false, 1.0), drag(1.0, true, true, 1.0), 1.0E-9);
    }

    @Test
    void noResistanceNoDrag() {
        assertEquals(0.0, drag(1.0, true, false, 0.0));
    }

    @Test
    void theHighestResistanceStillLetsThrough() {
        assertEquals(0.95, drag(1.0, true, false, 3.0), 1.0E-9);
    }

    @Test
    void aJumpRisesAsInTheOpen() {
        assertEquals(new Vec3(0.05, 0.42, -0.05), FoliageDrag.brake(new Vec3(0.1, 0.42, -0.1), 0.5, 0.2));
    }

    @Test
    void whatIsFasterThanAJumpIsBraked() {
        assertEquals(0.42 + 0.29, FoliageDrag.brake(new Vec3(0.0, 1.0, 0.0), 0.5, 0.2).y, 1.0E-9);
    }

    @Test
    void aFallHasADragOfItsOwn() {
        assertEquals(new Vec3(0.05, -0.8, -0.05), FoliageDrag.brake(new Vec3(0.1, -1.0, -0.1), 0.5, 0.2));
    }

    private static double drag(double share, boolean buried, boolean diving, double resistance) {
        return FoliageDrag.of(FoliageDrag.WAY, share, buried, diving, resistance);
    }
}
