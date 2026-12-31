package com.payangar.softleaves.client.foliage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.payangar.softleaves.client.moving.MovingLeaves;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The leaves block the camera is in, seen from the inside: its own faces look outwards, and are
 * culled. Draws them again around the camera, tinted and lit as the world's.
 */
public final class FoliageInterior {
    /** Keeps the faces off those of the neighbouring blocks, on the same planes. */
    private static final float INSET = 0.001F;

    private FoliageInterior() {}

    /** Submits the faces, if the camera is in foliage. */
    public static void submit(SubmitNodeCollector collector) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || minecraft.player.isSpectator()) {
            return;
        }
        Camera camera = minecraft.gameRenderer.mainCamera();
        Vec3 eyes = camera.position();
        BlockPos pos = BlockPos.containing(eyes);
        BlockState state = level.getBlockState(pos);
        // Out of the mesh, the block turns into a heap of leaves around the eyes.
        if (!(state.getBlock() instanceof LeavesBlock) || MovingLeaves.INSTANCE.isOutOfMesh(pos)) {
            return;
        }
        Set<Direction> faces = visibleFaces(level, state, pos);
        if (faces.isEmpty()) {
            return;
        }

        TextureAtlasSprite sprite = minecraft
                .getModelManager()
                .getBlockStateModelSet()
                .getParticleMaterial(state)
                .sprite();
        BlockTintSource tintSource = minecraft.getBlockColors().getTintSource(state, 0);
        int tint = ARGB.opaque(tintSource == null ? 0xFFFFFF : tintSource.colorInWorld(state, level, pos));

        // This pass draws in view space: turn back to the world's axes, at the block's place.
        PoseStack poseStack = new PoseStack();
        poseStack.mulPose(new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf())));
        poseStack.translate((float) (pos.getX() - eyes.x), (float) (pos.getY() - eyes.y), (float) (pos.getZ() - eyes.z));
        // The render type of text in the world: tested against the depth of the scene, which that
        // of the screen effects ignores.
        collector.submitCustomGeometry(poseStack, RenderTypes.text(sprite.atlasLocation()), (pose, builder) -> {
            for (Direction face : faces) {
                int color = ARGB.scaleRGB(tint, shadeOf(face));
                submitFace(builder, pose.pose(), face, sprite, color, lightAt(level, pos.relative(face)));
            }
        });
    }

    /**
     * The faces no neighbour shows on the same plane. Between two leaves blocks, the neighbour's own
     * face is there already, unless the graphics settings cull it.
     */
    private static Set<Direction> visibleFaces(ClientLevel level, BlockState state, BlockPos pos) {
        Set<Direction> faces = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            BlockState neighbour = level.getBlockState(pos.relative(direction));
            if (!(neighbour.getBlock() instanceof LeavesBlock)
                    || neighbour.skipRendering(state, direction.getOpposite())) {
                faces.add(direction);
            }
        }
        return faces;
    }

    /** Vanilla's shading of block faces by direction. */
    private static float shadeOf(Direction face) {
        return switch (face) {
            case UP -> 1.0F;
            case DOWN -> 0.5F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
        };
    }

    /** The packed light of the block a face looks at, as vanilla lights it. */
    private static int lightAt(ClientLevel level, BlockPos pos) {
        return level.getBrightness(LightLayer.SKY, pos) << 20 | level.getBrightness(LightLayer.BLOCK, pos) << 4;
    }

    /** One face of the unit cube, wound both ways to show whatever the culling. */
    private static void submitFace(
            VertexConsumer builder, Matrix4f pose, Direction face, TextureAtlasSprite sprite, int color, int light) {
        for (int i = 0; i < 4; i++) {
            submitCorner(builder, pose, face, i, sprite, color, light);
        }
        for (int i = 3; i >= 0; i--) {
            submitCorner(builder, pose, face, i, sprite, color, light);
        }
    }

    private static void submitCorner(
            VertexConsumer builder,
            Matrix4f pose,
            Direction face,
            int corner,
            TextureAtlasSprite sprite,
            int color,
            int light) {
        // The corners in order around the face: (0,0), (1,0), (1,1), (0,1).
        boolean right = corner == 1 || corner == 2;
        boolean top = corner >= 2;
        float across = right ? 1.0F - INSET : INSET;
        float along = top ? 1.0F - INSET : INSET;
        float depth = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F - INSET : INSET;
        VertexConsumer vertex =
                switch (face.getAxis()) {
                    case X -> builder.addVertex(pose, depth, along, across);
                    case Y -> builder.addVertex(pose, across, depth, along);
                    case Z -> builder.addVertex(pose, across, along, depth);
                };
        vertex.setUv(right ? sprite.getU1() : sprite.getU0(), top ? sprite.getV0() : sprite.getV1())
                .setColor(color)
                .setLight(light);
    }
}
