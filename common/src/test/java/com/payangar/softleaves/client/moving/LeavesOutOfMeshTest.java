package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.junit.jupiter.api.Test;

class LeavesOutOfMeshTest {
    private static final long BLOCK = BlockPos.asLong(3, 70, -5);
    private static final long SECTION = SectionPos.blockToSection(BLOCK);

    private long now = 100;
    private final LeavesOutOfMesh leaves = new LeavesOutOfMesh(() -> now);

    @Test
    void aBlockIsDrawnOnceTheMeshWithoutItIsDisplayed() {
        assertEquals(LongSet.of(SECTION), leaves.hide(LongSet.of(BLOCK)));
        assertTrue(leaves.isHidden(BLOCK));
        assertState(false, false);
        assertFalse(leaves.displayed(SECTION, 110));
        assertState(true, true);
    }

    @Test
    void aBlockIsDrawnUntilTheMeshWithItIsDisplayed() {
        goOut();
        assertEquals(LongSet.of(SECTION), leaves.hide(LongSet.of()));
        assertFalse(leaves.isHidden(BLOCK));
        assertState(true, false);
        assertFalse(leaves.displayed(SECTION, now + 1));
        assertTrue(leaves.blocks().isEmpty());
    }

    @Test
    void aMeshStartedBeforeTheRequestMayHoldTheBlockOrNot() {
        leaves.hide(LongSet.of(BLOCK));
        assertTrue(leaves.displayed(SECTION, 90), "the section has to be built again");
        assertState(true, false);
        leaves.displayed(SECTION, 110);
        assertState(true, true);
    }

    @Test
    void aBlockReachedAgainOnItsWayBackIsDrawnAllAlong() {
        goOut();
        leaves.hide(LongSet.of());
        long back = now + 1;
        now += 10;
        leaves.hide(LongSet.of(BLOCK));
        assertState(true, false);
        leaves.displayed(SECTION, back);
        assertState(true, false);
        leaves.displayed(SECTION, now + 1);
        assertState(true, true);
    }

    @Test
    void aBlockNoLongerReachedOnItsWayOutLeavesNoHole() {
        leaves.hide(LongSet.of(BLOCK));
        long without = now + 1;
        now += 10;
        leaves.hide(LongSet.of());
        leaves.displayed(SECTION, without);
        assertState(true, false);
        leaves.displayed(SECTION, now + 1);
        assertTrue(leaves.blocks().isEmpty());
    }

    @Test
    void anEmptySectionHoldsNoBlock() {
        leaves.hide(LongSet.of(BLOCK));
        assertFalse(leaves.displayed(SECTION, 0));
        assertState(true, true);
        leaves.hide(LongSet.of());
        leaves.displayed(SECTION, 0);
        assertState(true, false);
    }

    @Test
    void aBlockWithEveryFaceCulledIsNotAskedForForever() {
        goOut();
        leaves.hide(LongSet.of());
        assertTrue(leaves.displayed(SECTION, 0), "the empty mesh may be an older one");
        assertFalse(leaves.displayed(SECTION, 0));
        assertTrue(leaves.blocks().isEmpty());
    }

    @Test
    void anotherSectionChangesNothing() {
        leaves.hide(LongSet.of(BLOCK));
        leaves.displayed(SECTION + 1, 110);
        assertState(false, false);
    }

    @Test
    void whatStaysOutIsNotBuiltAgain() {
        goOut();
        assertTrue(leaves.hide(LongSet.of(BLOCK)).isEmpty());
        assertState(true, true);
    }

    @Test
    void aBlockThatIsNoLongerLeavesIsForgotten() {
        goOut();
        leaves.forget(BLOCK);
        assertFalse(leaves.isHidden(BLOCK));
        assertTrue(leaves.blocks().isEmpty());
    }

    private void goOut() {
        leaves.hide(LongSet.of(BLOCK));
        leaves.displayed(SECTION, ++now);
        now++;
    }

    private void assertState(boolean drawn, boolean out) {
        LeavesOutOfMesh.Block block = leaves.blocks().get(BLOCK);
        assertEquals(drawn, block.isDrawn(), "drawn");
        assertEquals(out, block.isOut(), "out");
    }
}
