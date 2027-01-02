package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Gives the leaves out of the mesh to the shaders of a pack: moved and opened here, since those of the mod
 * do not run. A patch of leaves that thins out is cut in smaller ones, each with the copy of the texture
 * that has the closest number of pixels.
 */
final class PackLeaves {
    /** How many times a quarter of a face is cut each way as it thins out. */
    private static final int CUTS = 2;

    /** And this close to the eyes, in blocks, where less than a patch separates the faces gone from the whole ones. */
    private static final int CLOSE_CUTS = 4;

    private static final float CLOSE = 0.6F;

    /** Position, texture, colour and light, all of which blend from corner to corner. */
    private static final int X = 0;

    private static final int U = 3;
    private static final int V = 4;
    private static final int COLOR = 5;
    private static final int SKY = 9;
    private static final int BLOCK = 10;
    private static final int SIZE = 11;

    private final VertexConsumer builder;
    private final FoliageView view;
    /** Which patches this builder takes: those with the texture of the block, those with a copy. */
    private final boolean whole;

    private final boolean thinned;

    private final Vector3f offset = new Vector3f();
    private final Vector3f origin;
    private final Vector3f at = new Vector3f();
    private final float[][] corners = new float[4][SIZE];
    private final float[] blended = new float[SIZE];
    private final int[] steps = new int[CLOSE_CUTS * CLOSE_CUTS];

    PackLeaves(VertexConsumer builder, FoliageView view, boolean whole, boolean thinned) {
        this.builder = builder;
        this.view = view;
        this.whole = whole;
        this.thinned = thinned;
        origin = FoliagePipeline.withinBlock(view.camera());
    }

    void drawStill(LeavesQuads quads, BlockPos pos) {
        LeavesQuads.Vertices vertices = quads.whole();
        place(pos);
        for (int quad = 0; whole && quad < vertices.quads(); quad++) {
            read(vertices, quad);
            emit(null, ThinnedLeaves.STEPS, 0.0F, 0.0F, 1.0F);
        }
    }

    /** @param opening from 0 to 1, how far its foliage opens around the eyes or before the body */
    void drawMoved(LeavesQuads quads, BlockPos pos, float opening) {
        LeavesQuads.Vertices vertices = quads.cut();
        place(pos);
        for (int quad = 0; quad < vertices.quads(); quad++) {
            read(vertices, quad);
            for (float[] corner : corners) {
                move(corner, opening);
            }
            thinOut(quads.copies()[quad / 4], at -> view.leftOfFace(at, opening));
        }
    }

    /** @param shown from 0 to 1, how much of the faces of {@link LeavesQuads#fromWithin} shows */
    void drawFromWithin(LeavesQuads quads, BlockPos pos, float shown) {
        LeavesQuads.Vertices vertices = quads.cut();
        place(pos);
        for (int quad = 0; quad < vertices.quads(); quad++) {
            read(vertices, quad);
            for (float[] corner : corners) {
                move(corner, shown);
            }
            thinOut(quads.copies()[quad / 4], at -> view.leftFromWithin(at, shown));
        }
    }

    /** What casts the shadow of a moved block: as it moves, but never open, which depends on the view alone. */
    void drawMovedShadow(LeavesQuads quads, BlockPos pos, float opening) {
        LeavesQuads.Vertices vertices = quads.cut();
        place(pos);
        for (int quad = 0; quad < vertices.quads(); quad++) {
            read(vertices, quad);
            for (float[] corner : corners) {
                move(corner, opening);
            }
            emit(null, ThinnedLeaves.STEPS, 0.0F, 0.0F, 1.0F);
        }
    }

    private void place(BlockPos pos) {
        offset.set(
                (float) (pos.getX() - view.camera().x),
                (float) (pos.getY() - view.camera().y),
                (float) (pos.getZ() - view.camera().z));
    }

    private void read(LeavesQuads.Vertices vertices, int quad) {
        for (int i = 0; i < 4; i++) {
            float[] corner = corners[i];
            int placed = (quad * 4 + i) * LeavesQuads.FLOATS;
            int shaded = (quad * 4 + i) * LeavesQuads.INTS;
            corner[X] = offset.x + vertices.placed()[placed];
            corner[X + 1] = offset.y + vertices.placed()[placed + 1];
            corner[X + 2] = offset.z + vertices.placed()[placed + 2];
            corner[U] = vertices.placed()[placed + 3];
            corner[V] = vertices.placed()[placed + 4];
            int color = vertices.shaded()[shaded];
            corner[COLOR] = ARGB.red(color);
            corner[COLOR + 1] = ARGB.green(color);
            corner[COLOR + 2] = ARGB.blue(color);
            corner[COLOR + 3] = ARGB.alpha(color);
            int light = vertices.shaded()[shaded + 1];
            corner[SKY] = LightCoordsUtil.smoothSky(light);
            corner[BLOCK] = LightCoordsUtil.smoothBlock(light);
        }
    }

    private void move(float[] corner, float opening) {
        at.set(corner[X], corner[X + 1], corner[X + 2]);
        view.push(at);
        corner[X] = at.x;
        corner[X + 1] = at.y;
        corner[X + 2] = at.z;
        float occlusion = corner[COLOR + 3] / 255.0F;
        float brightest = Math.max(corner[COLOR], Math.max(corner[COLOR + 1], corner[COLOR + 2])) / 255.0F;
        float lightened = view.lightened(at, opening, brightest * occlusion);
        if (lightened > 1.0F) {
            // First the occlusion, for the packs that read it apart.
            float open = Math.min(1.0F, occlusion * lightened);
            corner[COLOR + 3] = 255.0F * open;
            for (int i = 0; i < 3; i++) {
                corner[COLOR + i] = Math.min(255.0F, corner[COLOR + i] * occlusion * lightened / open);
            }
        }
    }

    /** What is left of a face at a point, from 0 to 1. */
    private interface Left {
        float at(Vector3f point);
    }

    private void thinOut(ThinnedLeaves.@Nullable Copies copies, Left leaves) {
        blend(0.5F, 0.5F);
        int cuts = at.set(blended[X], blended[X + 1], blended[X + 2]).length() < CLOSE ? CLOSE_CUTS : CUTS;
        int least = ThinnedLeaves.STEPS;
        int most = 0;
        for (int i = 0; i < cuts * cuts; i++) {
            blend((i % cuts + 0.5F) / cuts, (i / cuts + 0.5F) / cuts);
            at.set(blended[X], blended[X + 1], blended[X + 2]);
            float left = leaves.at(at);
            // Without copies, all or nothing.
            steps[i] = copies == null
                    ? Math.round(left) * ThinnedLeaves.STEPS
                    : Math.round(left * ThinnedLeaves.STEPS);
            least = Math.min(least, steps[i]);
            most = Math.max(most, steps[i]);
        }
        if (least == most) {
            emit(copies, least, 0.0F, 0.0F, 1.0F);
            return;
        }
        for (int i = 0; i < cuts * cuts; i++) {
            emit(copies, steps[i], (float) (i % cuts) / cuts, (float) (i / cuts) / cuts, 1.0F / cuts);
        }
    }

    /** Draws a square part of the patch, from a point of it, both from 0 to 1. */
    private void emit(ThinnedLeaves.@Nullable Copies copies, int step, float across, float along, float size) {
        if (step == 0 || !(step == ThinnedLeaves.STEPS ? whole : thinned)) {
            return;
        }
        emitCorner(copies, step, across, along);
        emitCorner(copies, step, across + size, along);
        emitCorner(copies, step, across + size, along + size);
        emitCorner(copies, step, across, along + size);
    }

    private void emitCorner(ThinnedLeaves.@Nullable Copies copies, int step, float across, float along) {
        blend(across, along);
        // From the corner of the block of the camera: see FoliagePipeline.placePack.
        builder.addVertex(blended[X] + origin.x, blended[X + 1] + origin.y, blended[X + 2] + origin.z)
                .setColor(ARGB.color(
                        Math.round(blended[COLOR + 3]),
                        Math.round(blended[COLOR]),
                        Math.round(blended[COLOR + 1]),
                        Math.round(blended[COLOR + 2])))
                .setUv(
                        copies == null ? blended[U] : copies.u(blended[U], step),
                        copies == null ? blended[V] : copies.v(blended[V], step))
                .setLight(Math.round(blended[SKY]) << 16 | Math.round(blended[BLOCK]))
                // The vertices for a pack have one, worked out from the four corners.
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    private void blend(float across, float along) {
        for (int i = 0; i < SIZE; i++) {
            blended[i] = Mth.lerp(
                    along,
                    Mth.lerp(across, corners[0][i], corners[1][i]),
                    Mth.lerp(across, corners[3][i], corners[2][i]));
        }
    }
}
