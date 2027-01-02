package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class LeavesQuadsTest {
    @Test
    void onlyTheFacesOfTheSidesAskedAreTurnedToTheInside() {
        LeavesQuads.Builder faces = new LeavesQuads.Builder();
        // Of a whole block: its bottom, facing down, its top, facing up, and one that crosses it.
        quad(faces, new float[][] {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}});
        quad(faces, new float[][] {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}});
        quad(faces, new float[][] {{0, 0, 0}, {1, 0, 1}, {1, 1, 1}, {0, 1, 0}});
        LeavesQuads.Vertices whole = faces.build();
        LeavesQuads all = new LeavesQuads(whole, whole, true, new ThinnedLeaves.Copies[3]);

        LeavesQuads below = all.fromWithin(Set.of(Direction.DOWN, Direction.EAST));
        assertEquals(1, below.whole().quads());
        assertEquals(4, below.cut().quads());
        assertEquals(new Vector3f(0.0F, 1.0F, 0.0F), normal(below.whole()));
        assertEquals(new Vector3f(0.0F, 1.0F, 0.0F), normal(below.cut()));
        float height = below.whole().vertex(0).y();
        assertTrue(height > 0.0F && height < 0.01F, "in the plane of the face of another block: " + height);
        assertFalse(below.opaque(), "nothing shows through its holes");
    }

    /** Another mod may keep something in the bytes next to those of the light. */
    @Test
    void whatIsNextToTheLightDoesNotChangeItHalfway() {
        LeavesQuads.Vertex dark = new LeavesQuads.Vertex(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1, 0x49001200);
        LeavesQuads.Vertex lit = new LeavesQuads.Vertex(1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1, 0x48F00340);
        assertEquals(0x00780020, dark.halfway(lit).light() & 0x00FF00FF);
    }

    private static void quad(LeavesQuads.Builder into, float[][] corners) {
        for (float[] corner : corners) {
            into.add(new LeavesQuads.Vertex(corner[0], corner[1], corner[2], 0.0F, 0.0F, -1, 0));
        }
    }

    /** Where the first face is seen from. */
    private static Vector3f normal(LeavesQuads.Vertices vertices) {
        Vector3f first = at(vertices, 0);
        return at(vertices, 1).sub(first).cross(at(vertices, 2).sub(first)).normalize().add(0.0F, 0.0F, 0.0F);
    }

    private static Vector3f at(LeavesQuads.Vertices vertices, int i) {
        LeavesQuads.Vertex vertex = vertices.vertex(i);
        return new Vector3f(vertex.x(), vertex.y(), vertex.z());
    }
}
