package com.payangar.softleaves.client.compat;

import com.payangar.softleaves.client.moving.BlockFaces;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The faces of a block for the sway of ImmersiveVFX, which slides their texture: it has to know where a vertex
 * is in the whole face, even once it is cut to bend. This goes next to the light, where there is a free byte
 * for each way, which {@code core/foliage_immersivevfx} reads.
 *
 * @param faces the faces, without it
 */
public record ImmersiveVfxFaces(BlockFaces faces) implements BlockFaces {
    private static final int LIGHT = 0x00FF00FF;

    /** The far end of a face: even, for the middle to be right in the middle. */
    private static final int FAR = 254;

    private record Corner(float x, float y, float z, float u, float v, int color, int light) {}

    @Override
    public void collect(
            ClientLevel level,
            BlockPos pos,
            BlockState state,
            BlockStateModel model,
            boolean occlusion,
            Corners corners) {
        List<Corner> face = new ArrayList<>(4);
        faces.collect(level, pos, state, model, occlusion, (x, y, z, u, v, color, light) -> {
            face.add(new Corner(x, y, z, u, v, color, light));
            if (face.size() == 4) {
                place(face, corners);
                face.clear();
            }
        });
    }

    private static void place(List<Corner> face, Corners into) {
        double middleU = face.stream().mapToDouble(Corner::u).average().orElseThrow();
        double middleV = face.stream().mapToDouble(Corner::v).average().orElseThrow();
        for (Corner corner : face) {
            int across = corner.u >= middleU ? FAR : 0;
            int along = corner.v >= middleV ? FAR : 0;
            int light = corner.light & LIGHT | across << 8 | along << 24;
            into.add(corner.x, corner.y, corner.z, corner.u, corner.v, corner.color, light);
        }
    }
}
