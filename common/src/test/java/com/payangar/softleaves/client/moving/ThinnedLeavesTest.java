package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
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

    @Test
    void aTextureWithBrokenMetadataHasNoCopy() throws IOException {
        ResourceMetadata broken = new ResourceMetadata() {
            @Override
            public <T> Optional<T> getSection(MetadataSectionType<T> type) {
                throw new JsonParseException("broken");
            }
        };
        byte[] png = png(SIZE);
        Resource texture = new Resource(null, () -> new ByteArrayInputStream(png), () -> broken);
        assertNull(ThinnedLeaves.thin(Identifier.withDefaultNamespace("copy"), texture, 1));
    }

    @Test
    void onlyTexturesOfReasonableSizeHaveCopies() throws IOException {
        byte[] small = png(128);
        byte[] large = png(256);
        assertTrue(ThinnedLeaves.hasRoomForCopies(new Resource(null, () -> new ByteArrayInputStream(small))));
        assertFalse(ThinnedLeaves.hasRoomForCopies(new Resource(null, () -> new ByteArrayInputStream(large))));
    }

    private static byte[] png(int size) throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB), "png", file);
        return file.toByteArray();
    }
}
