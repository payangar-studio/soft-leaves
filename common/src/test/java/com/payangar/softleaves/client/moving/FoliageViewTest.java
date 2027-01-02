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

    private FoliageView firstPerson(float glow) {
        return new FoliageView(field, CAMERA, glow, null, 0.3F, 0.9F);
    }

    /** The body is 4 blocks ahead. */
    private FoliageView thirdPerson() {
        return new FoliageView(field, CAMERA, 0.0F, new Vector3f(0.0F, 0.0F, 4.0F), 0.2F, 0.6F);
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
        firstPerson(0.0F).push(at);
        assertEquals(0.0F, expected.distance(at), 1.0E-5F);
    }

    @Test
    void theLeavesOfAnotherFoliageLookAsFromOutside() {
        FoliageView view = firstPerson(1.0F);
        Vector3f close = new Vector3f(0.7F, 0.0F, 0.0F);
        assertEquals(1.0F, view.leftOfFace(close, 0.0F));
        assertEquals(1.0F, view.lightened(close, 0.0F, 0.1F));
    }

    @Test
    void facesAreGoneAroundTheEyesAndWholeFartherAway() {
        FoliageView view = firstPerson(1.0F);
        assertEquals(0.0F, view.leftOfFace(new Vector3f(0.2F, 0.0F, 0.0F), 1.0F));
        assertEquals(1.0F, view.leftOfFace(new Vector3f(1.0F, 0.0F, 0.0F), 1.0F));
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
    void darkLeavesLightUpRightAroundTheEyesAndBrightOnesDoNotChange() {
        FoliageView view = firstPerson(1.0F);
        Vector3f close = new Vector3f(0.5F, 0.0F, 0.0F);
        assertTrue(view.lightened(close, 1.0F, 0.1F) > 1.5F, "the heart of foliage stays dark");
        assertEquals(1.0F, view.lightened(close, 1.0F, 0.9F));
        assertEquals(1.0F, view.lightened(new Vector3f(2.0F, 0.0F, 0.0F), 1.0F, 0.1F));
    }

    @Test
    void outerFacesAppearAsTheyComeCloserAndGoRightBeforeTheEyes() {
        FoliageView view = firstPerson(1.0F);
        assertEquals(0.0F, view.leftFromWithin(new Vector3f(4.6F, 0.0F, 0.0F), 1.0F));
        float far = view.leftFromWithin(new Vector3f(3.7F, 0.0F, 0.0F), 1.0F);
        assertTrue(far > 0.2F && far < 0.8F, "they pop up: " + far);
        assertEquals(1.0F, view.leftFromWithin(new Vector3f(2.0F, 0.0F, 0.0F), 1.0F));
        assertEquals(0.5F, view.leftFromWithin(new Vector3f(2.0F, 0.0F, 0.0F), 0.5F));
        assertEquals(0.0F, view.leftFromWithin(new Vector3f(0.2F, 0.0F, 0.0F), 1.0F));
    }
}
