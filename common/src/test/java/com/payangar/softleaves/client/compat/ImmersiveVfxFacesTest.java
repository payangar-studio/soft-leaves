package com.payangar.softleaves.client.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.payangar.softleaves.client.moving.BlockFaces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

class ImmersiveVfxFacesTest {
    /** Of the sky, then of the blocks, with something else next to each. */
    private static final int LIGHT = 0x12F03440;

    @Test
    void aVertexTellsWhereItIsInItsOwnFace() {
        // Two faces with different parts of the atlas, the second with its texture turned.
        BlockFaces faces = (level, pos, state, model, occlusion, corners) -> {
            float[][] texture = {
                {0.25F, 0.5F}, {0.25F, 0.75F}, {0.5F, 0.75F}, {0.5F, 0.5F},
                {0.75F, 0.25F}, {0.5F, 0.25F}, {0.5F, 0.0F}, {0.75F, 0.0F}
            };
            for (float[] at : texture) {
                corners.add(0.0F, 0.0F, 0.0F, at[0], at[1], -1, LIGHT);
            }
        };
        List<Integer> lights = new ArrayList<>();
        new ImmersiveVfxFaces(faces)
                .collect(null, null, null, null, true, (x, y, z, u, v, color, light) -> lights.add(light));

        int none = 0x00F00040;
        int across = 0x00F0FE40;
        int along = 0xFEF00040;
        int both = 0xFEF0FE40;
        assertEquals(List.of(none, along, both, across, both, along, none, across), lights);
        // The vertices of the cuts are averages.
        assertEquals(0x7FF07F40, ARGB.average(none, both));
    }
}
