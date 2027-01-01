package com.payangar.softleaves.client.moving;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FoliageViewTest {
    private static final Vec3 CAMERA = new Vec3(-100.3, 64.2, 1000.7);

    private final FoliageField field = new FoliageField();

    private FoliageView firstPerson(float glow, float heap) {
        return new FoliageView(field, CAMERA, glow, heap, null, 0.8F, 1.7F);
    }

    /** The body is 4 blocks ahead. */
    private FoliageView thirdPerson() {
        return new FoliageView(field, CAMERA, 0.0F, 0.0F, new Vector3f(0.0F, 0.0F, 4.0F), 0.2F, 0.6F);
    }

    @Test
    void leavesGoWhereTheSpringsPushThem() {
        field.strike(CAMERA.add(1.0, 0.0, 0.0), 1.0F, new Vec3(20.0, 0.0, 0.0), 1.0F);
        for (int i = 0; i < 5; i++) {
            field.advance(List.of(), 0.02F);
        }
        Vector3f at = new Vector3f(1.4F, 0.1F, 0.2F);
        Vector3f push = field.displacement(CAMERA.add(1.4F, 0.1F, 0.2F));
        assertTrue(push.length() > 0.05F, "nothing pushes: " + push);
        Vector3f expected = new Vector3f(at).add(push);
        firstPerson(0.0F, 0.0F).moveFace(at, 1.0F, true);
        assertEquals(0.0F, expected.distance(at), 1.0E-5F);
    }

    @Test
    void facesCrumpleAroundTheEyesOnly() {
        FoliageView view = firstPerson(0.0F, 1.0F);
        Vector3f close = new Vector3f(0.3F, 0.8F, 0.3F);
        Vector3f same = new Vector3f(close);
        Vector3f far = new Vector3f(2.5F, 0.0F, 0.0F);
        view.moveFace(close, 1.0F, true);
        view.moveFace(same, 1.0F, true);
        view.moveFace(far, 1.0F, true);
        assertTrue(close.distance(0.3F, 0.8F, 0.3F) > 0.01F, "the faces around the eyes are flat");
        assertEquals(close, same, "two faces no longer share a corner");
        assertEquals(new Vector3f(2.5F, 0.0F, 0.0F), far);
    }

    @Test
    void onlyTheCornersThatLeavesCloseInCrumple() {
        FoliageView view = firstPerson(0.0F, 1.0F);
        Vector3f edge = new Vector3f(0.3F, 0.8F, 0.3F);
        Vector3f elsewhere = new Vector3f(0.3F, 0.8F, 0.3F);
        view.moveFace(edge, 1.0F, false);
        view.moveFace(elsewhere, 0.0F, true);
        assertEquals(new Vector3f(0.3F, 0.8F, 0.3F), edge, "a corner open air touches moves");
        assertEquals(new Vector3f(0.3F, 0.8F, 0.3F), elsewhere, "the leaves of another foliage move");
    }

    @Test
    void theLeavesOfAnotherFoliageLookAsFromOutside() {
        FoliageView view = firstPerson(1.0F, 1.0F);
        Vector3f close = new Vector3f(0.7F, 0.0F, 0.0F);
        assertEquals(1.0F, view.leftOfFace(close, 0.0F));
        assertEquals(0.0F, view.leftOfHeap(close, 0.0F));
        assertEquals(1.0F, view.lightened(close, 0.0F, 0.1F));
    }

    @Test
    void facesAreGoneAroundTheEyesAndWholeFartherAway() {
        FoliageView view = firstPerson(1.0F, 1.0F);
        assertEquals(0.0F, view.leftOfFace(new Vector3f(0.7F, 0.0F, 0.0F), 1.0F));
        assertEquals(1.0F, view.leftOfFace(new Vector3f(1.8F, 0.0F, 0.0F), 1.0F));
    }

    @Test
    void theHeapShowsBetweenTheEyesAndTheFaces() {
        FoliageView view = firstPerson(1.0F, 1.0F);
        assertEquals(0.0F, view.leftOfHeap(new Vector3f(0.4F, 0.0F, 0.0F), 1.0F));
        assertEquals(1.0F, view.leftOfHeap(new Vector3f(1.3F, 0.0F, 0.0F), 1.0F));
        assertEquals(0.0F, view.leftOfHeap(new Vector3f(2.5F, 0.0F, 0.0F), 1.0F));
    }

    @Test
    void foliageThatOpensClearsTheLineToTheBody() {
        FoliageView view = thirdPerson();
        Vector3f before = new Vector3f(0.0F, 0.0F, 2.0F);
        assertEquals(0.0F, view.leftOfFace(before, 1.0F));
        assertEquals(1.0F, view.leftOfFace(before, 0.0F), "closed foliage opens");
        assertEquals(1.0F, view.leftOfFace(new Vector3f(3.0F, 0.0F, 2.0F), 1.0F), "it opens beside the body");
        assertEquals(1.0F, view.leftOfFace(new Vector3f(0.0F, 0.0F, 4.6F), 1.0F), "it opens behind the body");
    }

    @Test
    void darkLeavesLightUpAroundTheEyesAndBrightOnesDoNotChange() {
        FoliageView view = firstPerson(1.0F, 1.0F);
        Vector3f close = new Vector3f(0.5F, 0.0F, 0.0F);
        assertTrue(view.lightened(close, 1.0F, 0.1F) > 1.5F, "the heart of foliage stays dark");
        assertEquals(1.0F, view.lightened(close, 1.0F, 0.9F));
        assertEquals(1.0F, view.lightened(new Vector3f(2.5F, 0.0F, 0.0F), 1.0F, 0.1F));
    }
}
