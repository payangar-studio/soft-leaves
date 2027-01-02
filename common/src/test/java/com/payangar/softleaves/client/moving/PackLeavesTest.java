package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PackLeavesTest {
    /** Right before a quarter of a face, level with its middle, where its patches meet. */
    private static final Vec3 EYES = new Vec3(0.25, 0.25, -0.06);

    @Test
    void nothingIsLeftRightBeforeTheEyes() {
        List<Vector3f> drawn = draw(1.0F);
        assertFalse(drawn.isEmpty(), "the face is gone farther away too");
        assertFalse(coversTheView(drawn), "a patch is left right before the eyes: " + drawn);
        assertTrue(coversTheView(draw(0.0F)), "closed foliage has a hole");
    }

    /** Another mod may keep something in the bytes next to those of the light: no pack expects it. */
    @Test
    void aPackReceivesTheLightAlone() {
        LeavesQuads.Builder face = new LeavesQuads.Builder();
        for (int i = 0; i < 4; i++) {
            face.add(new LeavesQuads.Vertex(i % 2, i / 2, 0.0F, 0.0F, 0.0F, -1, 0x48F00340 + (i << 24)));
        }
        LeavesQuads quads = new LeavesQuads(face.build(), face.build(), false, new ThinnedLeaves.Copies[1]);
        FoliageView view = new FoliageView(new FoliageField(), EYES, 0.0F, null, 0.1F, 0.25F);
        List<Integer> lights = new ArrayList<>();
        new PackLeaves(recorder("setLight", light -> lights.add((int) light[0])), view, true, true)
                .drawStill(quads, BlockPos.ZERO);
        assertEquals(List.of(0xF00040, 0xF00040, 0xF00040, 0xF00040), lights);
    }

    /** The corners of the patches drawn of a quarter of a face, relative to the eyes. */
    private static List<Vector3f> draw(float opening) {
        LeavesQuads.Builder face = new LeavesQuads.Builder();
        for (float[] corner : new float[][] {{0.0F, 0.0F}, {0.5F, 0.0F}, {0.5F, 0.5F}, {0.0F, 0.5F}}) {
            face.add(new LeavesQuads.Vertex(corner[0], corner[1], 0.0F, corner[0], corner[1], -1, 0));
        }
        LeavesQuads.Vertices vertices = face.build();
        LeavesQuads quads = new LeavesQuads(vertices, vertices, false, new ThinnedLeaves.Copies[1]);
        FoliageView view = new FoliageView(new FoliageField(), EYES, 0.0F, null, 0.1F, 0.25F);
        List<Vector3f> corners = new ArrayList<>();
        VertexConsumer recorder = recorder(
                "addVertex", at -> corners.add(new Vector3f((float) at[0], (float) at[1], (float) at[2])));
        new PackLeaves(recorder, view, true, true).drawMoved(quads, BlockPos.ZERO, opening);
        corners.forEach(corner -> corner.sub(FoliagePipeline.withinBlock(EYES)));
        return corners;
    }

    private static boolean coversTheView(List<Vector3f> corners) {
        for (int i = 0; i < corners.size(); i += 4) {
            Vector3f from = corners.get(i);
            Vector3f to = corners.get(i + 2);
            if (from.x <= 1.0E-4F && from.y <= 1.0E-4F && to.x >= -1.0E-4F && to.y >= -1.0E-4F) {
                return true;
            }
        }
        return false;
    }

    private static VertexConsumer recorder(String recorded, Consumer<Object[]> into) {
        return (VertexConsumer) Proxy.newProxyInstance(
                PackLeavesTest.class.getClassLoader(), new Class<?>[] {VertexConsumer.class}, (self, method, args) -> {
                    if (method.getName().equals(recorded)) {
                        into.accept(args);
                    }
                    return self;
                });
    }
}
