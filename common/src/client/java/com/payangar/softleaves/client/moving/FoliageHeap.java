package com.payangar.softleaves.client.moving;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What a leaves block turns into around the eyes: planes across it in every direction, each with the whole
 * texture. Always the same for a block, so that nothing moves when it is made again.
 */
final class FoliageHeap {
    private static final int PLANES = 4;

    /** How far the middle of a plane may be from the one of the block, along each axis. */
    private static final float SPREAD = 0.25F;

    /** A plane leans up to this much from upright, in radians. */
    private static final float LEAN = 0.7F;

    /** How bright the planes are, before the shader lights them up: as dark as the heart of foliage. */
    private static final float DARKEST = 0.16F;

    private static final float BRIGHTEST = 0.36F;

    private FoliageHeap() {}

    static LeavesQuads.Vertices bake(ClientLevel level, BlockPos pos, BlockState state) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlasSprite sprite = minecraft
                .getModelManager()
                .getBlockStateModelSet()
                .getParticleMaterial(state)
                .sprite();
        BlockTintSource source = minecraft.getBlockColors().getTintSource(state, 0);
        int tint = source == null ? -1 : ARGB.opaque(source.colorInWorld(state, level, pos));
        int light = level.getBrightness(LightLayer.SKY, pos) << 20 | level.getBrightness(LightLayer.BLOCK, pos) << 4;
        RandomSource random = RandomSource.create(Mth.getSeed(pos));
        LeavesQuads.Builder heap = new LeavesQuads.Builder();
        for (int i = 0; i < PLANES; i++) {
            Vector3f middle = new Vector3f(spread(random), spread(random), spread(random));
            Quaternionf turn = new Quaternionf()
                    .rotateY((i + 0.8F * random.nextFloat()) * Mth.PI / PLANES)
                    .rotateX((2.0F * random.nextFloat() - 1.0F) * LEAN)
                    .rotateZ(random.nextInt(4) * Mth.HALF_PI);
            int color = ARGB.scaleRGB(tint, Mth.lerp(random.nextFloat(), DARKEST, BRIGHTEST));
            LeavesQuads.Vertex[] corners = new LeavesQuads.Vertex[4];
            for (int corner = 0; corner < 4; corner++) {
                boolean right = corner == 1 || corner == 2;
                boolean top = corner >= 2;
                Vector3f at = turn.transform(new Vector3f(right ? 0.5F : -0.5F, top ? 0.5F : -0.5F, 0.0F))
                        .add(middle);
                float u = right ? sprite.getU1() : sprite.getU0();
                float v = top ? sprite.getV0() : sprite.getV1();
                corners[corner] = new LeavesQuads.Vertex(at.x, at.y, at.z, u, v, color, light);
            }
            // Seen from both sides.
            for (int corner = 0; corner < 4; corner++) {
                heap.add(corners[corner]);
            }
            for (int corner = 3; corner >= 0; corner--) {
                heap.add(corners[corner]);
            }
        }
        return heap.build();
    }

    private static float spread(RandomSource random) {
        return 0.5F + (2.0F * random.nextFloat() - 1.0F) * SPREAD;
    }
}
