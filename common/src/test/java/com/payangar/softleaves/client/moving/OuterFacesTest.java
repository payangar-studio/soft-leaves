package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.GameBootstrap;
import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.foliage.LeavesLevel;
import com.payangar.softleaves.client.inside.EyesInFoliage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class OuterFacesTest {
    /** Two hedges 3 blocks thick, with 2 blocks of air in between. */
    private final FoliageSearch hedges =
            LeavesLevel.search(pos -> pos.getX() >= 0 && pos.getX() < 3 || pos.getX() >= 5 && pos.getX() < 8);

    private final EyesInFoliage eyes = EyesInFoliage.INSTANCE;

    @BeforeAll
    static void bootstrap() {
        GameBootstrap.run();
    }

    @AfterEach
    void leaveFoliage() {
        eyes.clear();
    }

    @Test
    void theyShowFromInsideOnlyAndNotAcrossOpenAir() {
        assertEquals(Map.of(), shownFrom(new Vec3(-0.1, 0.5, 0.5)), "they show from outside");

        Map<BlockPos, Float> shown = shownFrom(new Vec3(1.5, 0.5, 0.5));
        assertEquals(1.0F, shown.get(new BlockPos(0, 0, 0)), 0.01F);
        assertEquals(1.0F, shown.get(new BlockPos(2, 0, 0)), 0.01F);
        assertTrue(shown.keySet().stream().allMatch(pos -> pos.getX() == 0 || pos.getX() == 2), "shown: " + shown);
    }

    @Test
    void theyAppearLittleByLittleOnTheWayIn() {
        float last = 0.0F;
        for (int step = 1; step <= 20; step++) {
            float shown = shownFrom(new Vec3(0.01 * step, 0.5, 0.5)).getOrDefault(new BlockPos(2, 0, 0), 0.0F);
            assertTrue(shown >= last && shown - last < 0.2F, "from " + last + " to " + shown + " at " + step);
            last = shown;
        }
        assertEquals(1.0F, last, 0.01F);
    }

    /** How much of the faces of each block shows, once the eyes have been there for a second. */
    private Map<BlockPos, Float> shownFrom(Vec3 at) {
        for (int frame = 0; frame < 60; frame++) {
            eyes.advance(hedges, at, 0.0F, 1.0F / 60.0F);
        }
        LeavesQuads none =
                new LeavesQuads(new LeavesQuads.Builder().build(), null, false, new ThinnedLeaves.Copies[0]);
        OuterFaces faces = new OuterFaces();
        faces.find(hedges, at, pos -> false);
        Map<BlockPos, Float> all = new HashMap<>();
        faces.forEach(hedges, eyes, at, pos -> none, (quads, pos, shown) -> all.put(pos, shown));
        return all;
    }
}
