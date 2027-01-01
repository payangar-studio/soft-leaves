package com.payangar.softleaves.client.inside;

import com.mojang.blaze3d.platform.NativeImage;
import com.payangar.softleaves.CommonEntrypoint;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * The textures of the leaves on the screen. The mod holds a sheet of shapes for each tree, painted in the
 * colours of the block's own texture, whatever resource pack it comes from.
 */
final class LeafTextures {
    /** The layers of a sheet of the vignette, side by side from the farthest. */
    private static final int VIGNETTE_LAYERS = 3;

    /** The greys of a leaf in its sheet: this one is the darkest, and it has so many. */
    private static final int DARKEST = 0x60;

    private static final float GREYS = 0x60;

    private static final String OAK = "oak";

    private final Set<Identifier> registered = new HashSet<>();

    /** The leaves that brush past, two by two. */
    Identifier leaves(Identifier block) {
        return painted("brushing_leaves", block, LeafTextures::paintLeaves);
    }

    /** The images of the vignette, one above the other. */
    Identifier vignette(Identifier block) {
        return painted("leaves_vignette", block, LeafTextures::paintVignette);
    }

    private Identifier painted(String name, Identifier block, Painter painter) {
        Identifier id = id("painted/" + name + "/" + block.getNamespace() + "/" + block.getPath());
        if (registered.add(id)) {
            Minecraft.getInstance().getTextureManager().registerAndLoad(id, new Painted(id, name, block, painter));
        }
        return id;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, path);
    }

    @FunctionalInterface
    private interface Painter {
        NativeImage paint(NativeImage sheet, NativeImage block);
    }

    /** Vanilla paints it again with each reload of the resources. */
    private static final class Painted extends ReloadableTexture {
        private final String name;
        private final Identifier block;
        private final Painter painter;

        Painted(Identifier id, String name, Identifier block, Painter painter) {
            super(id);
            this.name = name;
            this.block = block;
            this.painter = painter;
        }

        @Override
        public TextureContents loadContents(ResourceManager resources) throws IOException {
            // Vanilla's checkerboard for a missing texture would fill the screen: the oak's leaves instead.
            Identifier colours = block.withPath(path -> "textures/" + path + ".png");
            if (resources.getResource(colours).isEmpty()) {
                colours = Identifier.withDefaultNamespace("textures/block/oak_leaves.png");
            }
            Identifier shapes = sheetOf(treeOf(block));
            if (resources.getResource(shapes).isEmpty()) {
                shapes = sheetOf(OAK);
            }
            try (TextureContents sheet = TextureContents.load(resources, shapes);
                    TextureContents leaves = TextureContents.load(resources, colours)) {
                return new TextureContents(painter.paint(sheet.image(), leaves.image()), null);
            }
        }

        private Identifier sheetOf(String tree) {
            return id("textures/misc/" + name + "/" + tree + ".png");
        }
    }

    /** Each tree of the game has leaves of its own shape; those of another mod have the oak's. */
    static String treeOf(Identifier block) {
        if (!block.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
            return OAK;
        }
        String tree = block.getPath()
                .substring(block.getPath().lastIndexOf('/') + 1)
                .replaceFirst("_leaves$", "");
        // The poplar has a texture for each of its colours.
        return tree.endsWith("_poplar") ? "poplar" : tree;
    }

    /**
     * A leaf is drawn in greys, each a place in the colours of the block. Blue is for a flower, where red is
     * a pixel of the block.
     */
    static NativeImage paintLeaves(NativeImage sheet, NativeImage block) {
        int[] palette = paletteOf(block);
        NativeImage image = new NativeImage(sheet.getWidth(), sheet.getHeight(), true);
        for (int y = 0; y < sheet.getHeight(); y++) {
            for (int x = 0; x < sheet.getWidth(); x++) {
                int pixel = sheet.getPixel(x, y);
                if (isOpaque(pixel)) {
                    boolean flower = ARGB.blue(pixel) > ARGB.green(pixel) + 64;
                    int color = flower
                            ? pixelOf(block, ARGB.red(pixel))
                            : inPalette(palette, (ARGB.red(pixel) - DARKEST) / GREYS);
                    image.setPixel(x, y, ARGB.opaque(color));
                }
            }
        }
        return image;
    }

    /**
     * The vignette is cut out of the block's texture, a layer seen through the holes of the next. Red is a
     * pixel of the block, or a place in its colours where blue is not 0; green is the light.
     */
    static NativeImage paintVignette(NativeImage sheet, NativeImage block) {
        int[] palette = paletteOf(block);
        int width = sheet.getWidth() / VIGNETTE_LAYERS;
        NativeImage image = new NativeImage(width, sheet.getHeight(), true);
        for (int layer = 0; layer < VIGNETTE_LAYERS; layer++) {
            for (int y = 0; y < sheet.getHeight(); y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = sheet.getPixel(x + layer * width, y);
                    int place = ARGB.red(pixel);
                    int color = ARGB.blue(pixel) > 0 ? inPalette(palette, place / 256.0F) : pixelOf(block, place);
                    if (ARGB.alpha(pixel) > 0 && isOpaque(color)) {
                        image.setPixel(x, y, ARGB.opaque(ARGB.scaleRGB(color, ARGB.green(pixel) / 255.0F)));
                    }
                }
            }
        }
        return image;
    }

    /** From the darkest colour of a block's leaves to the brightest, without its flowers. */
    private static int[] paletteOf(NativeImage block) {
        int[] all = colors(block, LeafTextures::isOpaque);
        int[] leaves = colors(block, pixel -> isOpaque(pixel) && ARGB.blue(pixel) <= ARGB.green(pixel));
        // A block mostly pink has no flowers of its own: its leaves are.
        return leaves.length * 3 > all.length * 2 ? leaves : all;
    }

    private static int[] colors(NativeImage image, IntPredicate which) {
        return Arrays.stream(image.getPixels())
                .filter(which)
                .boxed()
                .sorted(Comparator.comparingInt(LeafTextures::brightness))
                .mapToInt(Integer::intValue)
                .toArray();
    }

    private static int brightness(int color) {
        return 3 * ARGB.red(color) + 6 * ARGB.green(color) + ARGB.blue(color);
    }

    private static boolean isOpaque(int pixel) {
        return ARGB.alpha(pixel) > 127;
    }

    private static int inPalette(int[] palette, float place) {
        return palette.length == 0 ? -1 : palette[Mth.clamp((int) (place * palette.length), 0, palette.length - 1)];
    }

    /** A pixel by its column + 16 * its row: a resource pack may have larger textures, or animated ones. */
    private static int pixelOf(NativeImage block, int place) {
        // The frames of an animation may be one above the other, or side by side.
        int size = Math.min(block.getWidth(), block.getHeight());
        return block.getPixel(place % 16 * size / 16, place / 16 * size / 16);
    }
}
