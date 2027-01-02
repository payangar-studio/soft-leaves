package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The faces of a leaves block as its mesh would hold them, tinted and lit, in the block's space.
 *
 * @param whole for a block that nothing moves
 * @param cut the same faces, each cut in four to bend
 * @param opaque whether the graphics options fill the holes of its texture
 * @param copies of the texture of each face, for the shader packs
 */
record LeavesQuads(
        Vertices whole,
        Vertices cut,
        boolean opaque,
        ThinnedLeaves.@Nullable Copies[] copies) {
    /** The alpha tells the shader what a vertex belongs to: a block that must coincide with the one of the mesh, */
    private static final int STILL = 0;

    /** or a block out of the mesh, from this one, as seen from outside, by so many steps to fully open. */
    private static final int CLOSED = 1;

    private static final int OPENINGS = 100;

    /** Then the outer faces seen from within, by as many steps to fully shown. */
    private static final int FROM_WITHIN = CLOSED + OPENINGS + 1;

    /** How far from a side of the block a face may be and still close it, in blocks. */
    private static final float FLUSH = 0.001F;

    /** The faces seen from within are this far inside, in blocks: snow or a slab may have its own in their plane. */
    private static final float INSET = 0.004F;

    /** Colours and light are kept apart from the floats: some of them would not survive as one. */
    static final int FLOATS = 5;

    static final int INTS = 2;

    record Vertices(float[] placed, int[] shaded) {
        Vertex vertex(int i) {
            int at = i * FLOATS;
            return new Vertex(
                    placed[at],
                    placed[at + 1],
                    placed[at + 2],
                    placed[at + 3],
                    placed[at + 4],
                    shaded[i * INTS],
                    shaded[i * INTS + 1]);
        }

        int quads() {
            return shaded.length / INTS / 4;
        }

        /** Whether a face closes the block on this side. */
        private boolean closes(int quad, Direction side) {
            float border = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F : 0.0F;
            for (int i = quad * 4; i < quad * 4 + 4; i++) {
                if (Math.abs(placed[i * FLOATS + side.getAxis().ordinal()] - border) > FLUSH) {
                    return false;
                }
            }
            return true;
        }

        private ThinnedLeaves.@Nullable Copies copies(int quad) {
            float u = 0.0F;
            float v = 0.0F;
            for (int i = quad * 4; i < quad * 4 + 4; i++) {
                u += placed[i * FLOATS + 3] / 4.0F;
                v += placed[i * FLOATS + 4] / 4.0F;
            }
            return ThinnedLeaves.copiesAt(u, v);
        }

        /** With the ambient occlusion in the alpha, from the same vertices without it. */
        private Vertices separateOcclusion(Vertices plain) {
            int[] separated = shaded.clone();
            for (int i = 0; i < separated.length; i += INTS) {
                int lit = brightest(plain.shaded[i]);
                int occlusion = lit == 0 ? 255 : Math.min(255, Math.round(255.0F * brightest(shaded[i]) / lit));
                separated[i] = ARGB.color(occlusion, plain.shaded[i]);
            }
            return new Vertices(placed, separated);
        }

        private static int brightest(int color) {
            return Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color)));
        }
    }

    record Vertex(float x, float y, float z, float u, float v, int color, int light) {
        Vertex moved(Direction way, float by) {
            return new Vertex(
                    x + way.getStepX() * by,
                    y + way.getStepY() * by,
                    z + way.getStepZ() * by,
                    u,
                    v,
                    color,
                    light);
        }

        Vertex halfway(Vertex other) {
            int sky = ((light >>> 16) + (other.light >>> 16)) / 2;
            int block = ((light & 0xFFFF) + (other.light & 0xFFFF)) / 2;
            return new Vertex(
                    (x + other.x) / 2.0F,
                    (y + other.y) / 2.0F,
                    (z + other.z) / 2.0F,
                    (u + other.u) / 2.0F,
                    (v + other.v) / 2.0F,
                    ARGB.average(color, other.color),
                    sky << 16 | block);
        }
    }

    static final class Builder {
        private final FloatArrayList placed = new FloatArrayList();
        private final IntArrayList shaded = new IntArrayList();

        void add(Vertex vertex) {
            placed.addElements(
                    placed.size(), new float[] {vertex.x, vertex.y, vertex.z, vertex.u, vertex.v});
            shaded.addElements(shaded.size(), new int[] {vertex.color, vertex.light});
        }

        Vertices build() {
            return new Vertices(placed.toFloatArray(), shaded.toIntArray());
        }
    }

    /** @param separateOcclusion whether the ambient occlusion goes to the alpha, for the packs that want it there */
    static LeavesQuads bake(
            BlockFaces faces, ClientLevel level, BlockPos pos, BlockState state, boolean separateOcclusion) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean occlusion = minecraft.options.ambientOcclusion().get();
        Vertices whole = collect(faces, level, pos, state, occlusion);
        if (separateOcclusion) {
            whole = whole.separateOcclusion(collect(faces, level, pos, state, false));
        }
        return of(whole, ModelBlockRenderer.forceOpaque(minecraft.options.cutoutLeaves().get(), state));
    }

    private static LeavesQuads of(Vertices whole, boolean opaque) {
        ThinnedLeaves.Copies[] copies = new ThinnedLeaves.Copies[whole.quads()];
        Arrays.setAll(copies, whole::copies);
        return new LeavesQuads(whole, cutInFour(whole), opaque, copies);
    }

    /** The faces on these sides, turned to the inside of the block. Always with their holes, to see out. */
    LeavesQuads fromWithin(Set<Direction> sides) {
        Builder turned = new Builder();
        for (int quad = 0; quad < whole.quads(); quad++) {
            for (Direction side : sides) {
                if (whole.closes(quad, side)) {
                    // From the same corner: the quad stays split along the same diagonal.
                    for (int corner : new int[] {0, 3, 2, 1}) {
                        turned.add(whole.vertex(quad * 4 + corner).moved(side.getOpposite(), INSET));
                    }
                }
            }
        }
        return of(turned.build(), false);
    }

    private static Vertices collect(
            BlockFaces faces, ClientLevel level, BlockPos pos, BlockState state, boolean occlusion) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        Builder collected = new Builder();
        faces.collect(
                level,
                pos,
                state,
                model,
                occlusion,
                (x, y, z, u, v, color, light) -> collected.add(new Vertex(x, y, z, u, v, color, light)));
        return collected.build();
    }

    private static Vertices cutInFour(Vertices whole) {
        Builder cut = new Builder();
        for (int quad = 0; quad < whole.quads(); quad++) {
            List<Vertex> corners = new ArrayList<>(4);
            for (int i = quad * 4; i < quad * 4 + 4; i++) {
                corners.add(whole.vertex(i));
            }
            cutInFour(corners, cut);
        }
        return cut.build();
    }

    private static void cutInFour(List<Vertex> corners, Builder into) {
        // The game splits a quad along this diagonal: with the middle on it, the cut changes no shade.
        Vertex middle = corners.get(0).halfway(corners.get(2));
        for (int i = 0; i < 4; i++) {
            Vertex[] quarter = new Vertex[4];
            quarter[i] = corners.get(i);
            quarter[(i + 1) % 4] = corners.get(i).halfway(corners.get((i + 1) % 4));
            quarter[(i + 2) % 4] = middle;
            quarter[(i + 3) % 4] = corners.get((i + 3) % 4).halfway(corners.get(i));
            for (Vertex vertex : quarter) {
                into.add(vertex);
            }
        }
    }

    /** Draws the block over the one of the mesh, or as it was there. */
    void drawStill(VertexConsumer builder, BlockPos pos, Vec3 camera) {
        draw(whole, STILL, builder, pos, camera);
    }

    /**
     * Draws the block out of the mesh, moved by the springs and opened by the eyes.
     *
     * @param opening from 0 to 1, how far its foliage opens around the eyes or before the body
     */
    void draw(VertexConsumer builder, BlockPos pos, Vec3 camera, float opening) {
        draw(cut, CLOSED + Math.round(OPENINGS * opening), builder, pos, camera);
    }

    /**
     * Draws the faces of {@link #fromWithin}.
     *
     * @param shown from 0 to 1, how much of them shows
     */
    void drawFromWithin(VertexConsumer builder, BlockPos pos, Vec3 camera, float shown) {
        draw(cut, FROM_WITHIN + Math.round(OPENINGS * shown), builder, pos, camera);
    }

    private static void draw(Vertices vertices, int alpha, VertexConsumer builder, BlockPos pos, Vec3 camera) {
        float[] placed = vertices.placed;
        int[] shaded = vertices.shaded;
        float x = (float) (pos.getX() - camera.x);
        float y = (float) (pos.getY() - camera.y);
        float z = (float) (pos.getZ() - camera.z);
        for (int i = 0, j = 0; i < placed.length; i += FLOATS, j += INTS) {
            builder.addVertex(x + placed[i], y + placed[i + 1], z + placed[i + 2])
                    .setColor(ARGB.color(alpha, shaded[j]))
                    .setUv(placed[i + 3], placed[i + 4])
                    .setLight(shaded[j + 1]);
        }
    }
}
