package com.payangar.softleaves.client.inside;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

class LeafTexturesTest {
    private static final int DARK = 0xFF204010;
    private static final int BRIGHT = 0xFF60A030;
    private static final int PINK = 0xFFE080C0;
    private static final int CLEAR = 0;

    @Test
    void greysArePlacesInTheColoursOfTheBlock() {
        try (NativeImage block = block(DARK, BRIGHT, CLEAR, CLEAR);
                NativeImage sheet = row(0xFF606060, 0xFFBFBFBF, CLEAR);
                NativeImage painted = LeafTextures.paintLeaves(sheet, block)) {
            assertEquals(DARK, painted.getPixel(0, 0));
            assertEquals(BRIGHT, painted.getPixel(1, 0));
            assertEquals(0, ARGB.alpha(painted.getPixel(2, 0)));
        }
    }

    @Test
    void flowersAreLeftOutOfTheColoursOfGreenLeaves() {
        try (NativeImage block = block(DARK, BRIGHT, BRIGHT, DARK, PINK);
                // The brightest grey, then a flower: the fifth pixel of the block.
                NativeImage sheet = row(0xFFBFBFBF, 0xFF0400FF);
                NativeImage painted = LeafTextures.paintLeaves(sheet, block)) {
            assertEquals(BRIGHT, painted.getPixel(0, 0));
            assertEquals(PINK, painted.getPixel(1, 0));
        }
    }

    @Test
    void aBlockMostlyPinkKeepsItsPink() {
        try (NativeImage block = block(PINK, PINK, PINK, DARK);
                NativeImage sheet = row(0xFFBFBFBF);
                NativeImage painted = LeafTextures.paintLeaves(sheet, block)) {
            assertEquals(PINK, painted.getPixel(0, 0));
        }
    }

    @Test
    void theClosestLayerOfTheVignetteHidesTheOthers() {
        try (NativeImage block = block(DARK, BRIGHT);
                // One pixel for each layer, from the farthest: the last one is the second pixel of the block.
                NativeImage sheet = row(0xFF00FF00, CLEAR, 0xFF01FF00);
                NativeImage painted = LeafTextures.paintVignette(sheet, block)) {
            assertEquals(1, painted.getWidth());
            assertEquals(BRIGHT, painted.getPixel(0, 0));
        }
    }

    @Test
    void theFramesOfAnAnimatedBlockMayBeSideBySide() {
        try (NativeImage block = new NativeImage(32, 16, true);
                // A flower: the first pixel of the last row of the block.
                NativeImage sheet = row(0xFFF000FF)) {
            block.setPixel(0, 15, PINK);
            try (NativeImage painted = LeafTextures.paintLeaves(sheet, block)) {
                assertEquals(PINK, painted.getPixel(0, 0));
            }
        }
    }

    @Test
    void onlyTheTreesOfTheGameHaveTheirOwnShapes() {
        assertEquals("cherry", LeafTextures.treeOf(Identifier.withDefaultNamespace("block/cherry_leaves")));
        assertEquals("oak", LeafTextures.treeOf(Identifier.fromNamespaceAndPath("other", "block/cherry_leaves")));
    }

    /** A texture of 16 pixels, transparent but for the first ones. */
    private static NativeImage block(int... pixels) {
        NativeImage image = new NativeImage(16, 16, true);
        for (int i = 0; i < pixels.length; i++) {
            image.setPixel(i, 0, pixels[i]);
        }
        return image;
    }

    private static NativeImage row(int... pixels) {
        NativeImage image = new NativeImage(pixels.length, 1, true);
        for (int i = 0; i < pixels.length; i++) {
            image.setPixel(i, 0, pixels[i]);
        }
        return image;
    }
}
