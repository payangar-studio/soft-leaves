package com.payangar.softleaves.client.inside;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.payangar.softleaves.GameBootstrap;
import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.foliage.LeavesLevel;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EyesInFoliageTest {
    private static final float FRAME = 1.0F / 60.0F;
    private static final Vec3 HEART = new Vec3(5.5, 0.5, 0.5);
    private static final Vec3 FAR = new Vec3(-5.5, 0.5, 0.5);

    @BeforeAll
    static void bootstrap() {
        GameBootstrap.run();
    }

    private final EyesInFoliage eyes = new EyesInFoliage();

    @Test
    void nothingJumpsWhenTheEyesDo() {
        FoliageSearch foliage = LeavesLevel.search(pos -> pos.getX() >= 0);
        eyes.advance(foliage, HEART, 0.0F, FRAME);
        assertTrue(eyes.entered() < 0.2F && eyes.deep() < 0.2F, eyes.entered() + ", " + eyes.deep());
        stay(foliage, HEART);
        assertEquals(1.0F, eyes.entered(), 0.01F);
        assertEquals(1.0F, eyes.deep(), 0.01F);
        eyes.advance(foliage, FAR, 0.0F, FRAME);
        assertTrue(eyes.entered() > 0.8F, "left at once: " + eyes.entered());
        stay(foliage, FAR);
        assertEquals(0.0F, eyes.entered());
        assertEquals(0.0F, eyes.glow());
    }

    @Test
    void nothingChangesBeforeTheEyesAreIn() {
        // Standing under leaves two blocks above the ground.
        stay(LeavesLevel.search(pos -> pos.getY() >= 2), new Vec3(0.5, 1.62, 0.5));
        assertEquals(0.0F, eyes.entered());
        assertEquals(0.0F, eyes.glow());
        assertTrue(eyes.wholeFrom(false) < 0.38F, "the leaves overhead vanish: whole from " + eyes.wholeFrom(false));
    }

    @Test
    void theHeartOfFoliageIsLitOnceTheFacesBeforeItAreGone() {
        stay(LeavesLevel.search(pos -> pos.getX() >= 0), new Vec3(-eyes.goneWithin(false), 0.5, 0.5));
        assertEquals(0.0F, eyes.entered());
        assertEquals(1.0F, eyes.glow(), 0.01F);
    }

    @Test
    void leavesAcrossAGapOfAirStayClosed() {
        FoliageSearch foliage = LeavesLevel.search(pos -> pos.getX() != 1);
        Vec3 at = new Vec3(0.7, 0.5, 0.5);
        assertEquals(1.0F, EyesInFoliage.opening(foliage, new BlockPos(0, 0, 0), at));
        assertEquals(1.0F, EyesInFoliage.opening(foliage, new BlockPos(0, 2, 1), at));
        assertEquals(0.0F, EyesInFoliage.opening(foliage, new BlockPos(2, 0, 0), at));
        assertEquals(0.0F, EyesInFoliage.opening(foliage, new BlockPos(2, 1, 1), at));
    }

    @Test
    void leavesBehindTheOnesBrokenCloseLittleByLittle() {
        BlockPos behind = new BlockPos(2, 0, 0);
        LongSet blocks = LongSet.of(behind.asLong());
        Vec3 at = new Vec3(0.9, 0.5, 0.5);
        eyes.open(LeavesLevel.search(pos -> true), blocks, at, FRAME);
        assertEquals(1.0F, eyes.openingOf(behind.asLong()), "it does not open at once");
        FoliageSearch broken = LeavesLevel.search(pos -> pos.getX() != 1);
        eyes.open(broken, blocks, at, FRAME);
        assertTrue(eyes.openingOf(behind.asLong()) > 0.8F, "closed at once: " + eyes.openingOf(behind.asLong()));
        for (int i = 0; i < 120; i++) {
            eyes.open(broken, blocks, at, FRAME);
        }
        assertEquals(0.0F, eyes.openingOf(behind.asLong()));
    }

    @Test
    void theEdgesOfTheScreenFillAsTheHeadGoesInAndEmptySlower() {
        FoliageSearch foliage = LeavesLevel.search(pos -> pos.getX() >= 0);
        int in = 0;
        for (; eyes.framed() < 0.9F; in++) {
            eyes.advance(foliage, new Vec3(0.2, 0.5, 0.5), 0.0F, FRAME);
        }
        assertTrue(in * FRAME < 0.12F, "filled after " + in + " frames");
        int out = 0;
        for (; eyes.framed() > 0.1F; out++) {
            eyes.advance(foliage, new Vec3(-0.2, 0.5, 0.5), 0.0F, FRAME);
        }
        assertTrue(out > in, "emptied after " + out + " frames, filled after " + in);
    }

    @Test
    void onlyLeavesLoseTheirOutline() {
        assertTrue(!eyes.hidesOutline(Blocks.OAK_LEAVES.defaultBlockState()));
        stay(LeavesLevel.search(pos -> true), HEART);
        assertTrue(eyes.hidesOutline(Blocks.OAK_LEAVES.defaultBlockState()));
        assertTrue(!eyes.hidesOutline(Blocks.OAK_LOG.defaultBlockState()));
    }

    private void stay(FoliageSearch foliage, Vec3 at) {
        for (int i = 0; i < 180; i++) {
            eyes.advance(foliage, at, 0.0F, FRAME);
        }
    }
}
