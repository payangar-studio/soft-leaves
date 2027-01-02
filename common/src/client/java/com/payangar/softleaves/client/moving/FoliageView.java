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
 * @param sight the middle of the body to keep in sight in third person, null in first person
 * @param goneWithin the faces of the blocks closer to the eyes than this are gone
 * @param wholeFrom those farther than this are whole
 */
record FoliageView(
        FoliageField field,
        Vec3 camera,
        float glow,
        @Nullable Vector3f sight,
        float goneWithin,
        float wholeFrom) {
    private static final float GLOW = 2.0F;
    private static final float LIGHTENED = 0.6F;

    /** They light up this close to the eyes, less and less up to there, in blocks. */
    private static final float LIT_WITHIN = 0.5F;

    private static final float LIT_UP_TO = 2.0F;

    /** Packs crush the dark tones of the image: without this, the heart of a tree is black in broad daylight. */
    private static final float PACK_GLOW = 1.8F;

    /** Moves a corner of the faces of a block, by the springs. */
    void push(Vector3f at) {
        at.add(field.displacement(camera.add(at.x, at.y, at.z)));
    }

    /**
     * What is left of the faces of the blocks at a point, from 0 to 1.
     *
     * @param opening how far their foliage opens around the eyes or before the body
     */
    float leftOfFace(Vector3f at, float opening) {
        float left = opening > 0.0F ? smoothstep(goneWithin * opening, wholeFrom * opening, at.length()) : 1.0F;
        return left * leftBeforeBody(at, opening);
    }

    /**
     * What is left of the outer faces of foliage at a point, seen from within, from 0 to 1.
     *
     * @param shown how much of those of their block show
     */
    float leftFromWithin(Vector3f at, float shown) {
        float far = smoothstep(OuterFaces.WHOLE_WITHIN, OuterFaces.GONE_FROM, at.length());
        return smoothstep(goneWithin, wholeFrom, at.length()) * shown * (1.0F - far);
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

    /** How many times brighter leaves are at a point for a pack, by the brightness of their brightest channel. */
    float lightened(Vector3f at, float opening, float brightness) {
        float lit = glow * opening * (1.0F - smoothstep(LIT_WITHIN, LIT_UP_TO, at.length()));
        if (lit <= 0.0F || brightness <= 0.0F) {
            return 1.0F;
        }
        float more = brightness * (1.0F + GLOW * (1.0F - brightness));
        float lightened =
                Math.max(brightness, more / (float) Math.sqrt(1.0F + more * more / (LIGHTENED * LIGHTENED)));
        float shown = Mth.lerp(lit, brightness, lightened);
        float gain = Mth.lerp(lit, 1.0F, PACK_GLOW);
        return Math.max(shown, Math.min(LIGHTENED, shown * gain)) / brightness;
    }

    private static float smoothstep(float from, float to, float value) {
        return (float) Mth.smoothstep(Mth.clamp((value - from) / (to - from), 0.0F, 1.0F));
    }
}
