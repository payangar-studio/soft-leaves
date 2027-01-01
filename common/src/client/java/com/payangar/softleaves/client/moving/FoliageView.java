package com.payangar.softleaves.client.moving;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Where leaves go, and what is left of them, seen from a point: what the shaders {@code core/foliage} work
 * out, for the packs that replace them. The points are relative to the camera.
 *
 * @param glow how much the leaves around the eyes light up
 * @param heap how much of the heap shows
 * @param sight the middle of the body to keep in sight in third person, null in first person
 * @param goneWithin the faces of the blocks closer to the eyes than this are gone
 * @param wholeFrom those farther than this are whole
 */
record FoliageView(
        FoliageField field,
        Vec3 camera,
        float glow,
        float heap,
        @Nullable Vector3f sight,
        float goneWithin,
        float wholeFrom) {
    private static final float GLOW = 2.0F;
    private static final float LIGHTENED = 0.6F;

    /** Packs crush the dark tones of the image: without this, the heart of a tree is black in broad daylight. */
    private static final float PACK_GLOW = 1.8F;

    /** The places repeat after so many blocks. */
    private static final double PLACES = 64.0;

    /** Moves a corner of the faces of a block. */
    void moveFace(Vector3f at) {
        if (heap > 0.0F) {
            crumple(at);
        }
        push(at);
    }

    /** Moves a corner by the springs alone. */
    void push(Vector3f at) {
        at.add(field.displacement(camera.add(at.x, at.y, at.z)));
    }

    private void crumple(Vector3f at) {
        float fading = 1.0F - smoothstep(1.2F, 2.4F, at.length());
        if (fading == 0.0F) {
            return;
        }
        double x = corner(at.x + camera.x);
        double y = corner(at.y + camera.y);
        double z = corner(at.z + camera.z);
        float most = 0.45F * heap * fading;
        at.add(
                most * offset(x * 12.9898 + y * 78.233 + z * 37.719),
                most * offset(x * 39.346 + y * 11.135 + z * 83.155),
                most * offset(x * 73.156 + y * 52.235 + z * 9.151));
    }

    private static double corner(double coordinate) {
        return Mth.positiveModulo(Math.rint(coordinate * 2.0), 2.0 * PLACES);
    }

    private static float offset(double seed) {
        return (float) Mth.frac(Math.sin(seed) * 43758.5453) - 0.5F;
    }

    /**
     * What is left of the faces of the blocks at a point, from 0 to 1.
     *
     * @param opening how far their foliage opens before the body
     */
    float leftOfFace(Vector3f at, float opening) {
        // In third person, only the foliage that opens clears the camera.
        float clearing = sight == null ? 1.0F : opening;
        float left = wholeFrom * clearing > 0.0F
                ? smoothstep(goneWithin * clearing, wholeFrom * clearing, at.length())
                : 1.0F;
        return left * leftBeforeBody(at, opening);
    }

    /** Between the camera and the body, fewer and fewer towards the line of sight. */
    private float leftBeforeBody(Vector3f at, float opening) {
        if (sight == null || opening <= 0.0F) {
            return 1.0F;
        }
        float far = sight.length();
        float along = at.dot(sight) / far;
        float off = (float) Math.sqrt(Math.max(0.0F, at.lengthSquared() - along * along))
                / (0.8F + 1.8F * Mth.clamp(along / far, 0.0F, 1.0F));
        float left = Math.max(smoothstep(0.1F, 1.0F, off), smoothstep(far - 0.05F, far + 0.5F, along));
        return Mth.lerp(opening, 1.0F, left);
    }

    /** What is left of the heap at a point, from 0 to 1. */
    float leftOfHeap(Vector3f at) {
        float away = at.length();
        return heap * smoothstep(0.5F, 1.1F, away) * (1.0F - smoothstep(1.6F, 2.4F, away));
    }

    /** How many times brighter leaves are at a point for a pack, by the brightness of their brightest channel. */
    float lightened(Vector3f at, float brightness) {
        float lit = glow * (1.0F - smoothstep(0.8F, 2.4F, at.length()));
        if (lit <= 0.0F || brightness <= 0.0F) {
            return 1.0F;
        }
        float more = brightness * (1.0F + GLOW * (1.0F - brightness));
        float lightened =
                Math.max(brightness, more / (float) Math.sqrt(1.0F + more * more / (LIGHTENED * LIGHTENED)));
        float shown = Mth.lerp(lit, brightness, lightened);
        // Up to the farthest leaves of the heap, which fill most of the view.
        float gain = Mth.lerp(glow * (1.0F - smoothstep(1.6F, 2.4F, at.length())), 1.0F, PACK_GLOW);
        return Math.max(shown, Math.min(LIGHTENED, shown * gain)) / brightness;
    }

    private static float smoothstep(float from, float to, float value) {
        return (float) Mth.smoothstep(Mth.clamp((value - from) / (to - from), 0.0F, 1.0F));
    }
}
