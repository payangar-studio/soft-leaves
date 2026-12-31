package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The faces of a leaves block as its mesh would hold them, tinted and lit, in the block's space.
 *
 * @param whole for a block that nothing moves
 * @param cut the same faces, each cut in four to bend
 * @param opaque whether the graphics options fill the holes of its texture
 */
record LeavesQuads(Vertices whole, Vertices cut, boolean opaque) {
    /** Colours and light are kept apart from the floats: some of them would not survive as one. */
    private static final int FLOATS = 5;

    private static final int INTS = 2;

    private record Vertices(float[] placed, int[] shaded) {}

    private record Vertex(float x, float y, float z, float u, float v, int color, int light) {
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

    private static final class Builder {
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

    static LeavesQuads bake(BlockFaces faces, ClientLevel level, BlockPos pos, BlockState state) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        Builder whole = new Builder();
        Builder cut = new Builder();
        List<Vertex> corners = new ArrayList<>();
        faces.collect(level, pos, state, model, (x, y, z, u, v, color, light) -> {
            corners.add(new Vertex(x, y, z, u, v, color, light));
            if (corners.size() == 4) {
                corners.forEach(whole::add);
                cutInFour(corners, cut);
                corners.clear();
            }
        });
        boolean opaque = ModelBlockRenderer.forceOpaque(minecraft.options.cutoutLeaves().get(), state);
        return new LeavesQuads(whole.build(), cut.build(), opaque);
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

    /**
     * Draws the block, relative to the camera.
     *
     * @param moves whether the springs reach it
     */
    void draw(VertexConsumer builder, BlockPos pos, Vec3 camera, boolean moves) {
        Vertices vertices = moves ? cut : whole;
        float[] placed = vertices.placed;
        int[] shaded = vertices.shaded;
        float x = (float) (pos.getX() - camera.x);
        float y = (float) (pos.getY() - camera.y);
        float z = (float) (pos.getZ() - camera.z);
        // The shader leaves a transparent vertex where it is.
        int alpha = moves ? 0xFF : 0;
        for (int i = 0, j = 0; i < placed.length; i += FLOATS, j += INTS) {
            builder.addVertex(x + placed[i], y + placed[i + 1], z + placed[i + 2])
                    .setColor(ARGB.color(alpha, shaded[j]))
                    .setUv(placed[i + 3], placed[i + 4])
                    .setLight(shaded[j + 1]);
        }
    }
}
