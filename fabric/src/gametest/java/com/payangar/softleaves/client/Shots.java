package com.payangar.softleaves.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;

/** Screenshots, and how much they differ. */
public final class Shots {
    private Shots() {}

    public static BufferedImage take(ClientGameTestContext context, String name) {
        // Leaves fall off the trees now and then.
        context.runOnClient(client -> client.particleEngine.clearParticles());
        try {
            return ImageIO.read(save(context, name).toFile());
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** The test API draws the frame without the update that comes first in the game, which Sodium needs. */
    public static Path save(ClientGameTestContext context, String name) {
        context.runOnClient(client -> client.gameRenderer.update(DeltaTracker.ONE, true));
        return context.takeScreenshot(name);
    }

    /** How many pixels are off by more than {@code shade} on a channel. */
    public static int differences(int shade, BufferedImage expected, BufferedImage actual) {
        int differences = 0;
        for (int y = 0; y < expected.getHeight(); y++) {
            for (int x = 0; x < expected.getWidth(); x++) {
                int a = expected.getRGB(x, y);
                int b = actual.getRGB(x, y);
                int off = 0;
                for (int shift = 0; shift < 24; shift += 8) {
                    off = Math.max(off, Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)));
                }
                differences += off > shade ? 1 : 0;
            }
        }
        return differences;
    }

    /** The middle of a screenshot, this part of its width and of its height. */
    public static BufferedImage middle(BufferedImage image, double part) {
        int width = (int) (image.getWidth() * part);
        int height = (int) (image.getHeight() * part);
        return image.getSubimage((image.getWidth() - width) / 2, (image.getHeight() - height) / 2, width, height);
    }

    /** How much of an image a magenta world covers, in the shade or not, from 0 to 1. */
    public static double magenta(BufferedImage image) {
        int magenta = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int color = image.getRGB(x, y);
                int least = Math.min(color >> 16 & 0xFF, color & 0xFF);
                magenta += least > 20 && least > 1.5 * (color >> 8 & 0xFF) ? 1 : 0;
            }
        }
        return (double) magenta / (image.getWidth() * image.getHeight());
    }
}
