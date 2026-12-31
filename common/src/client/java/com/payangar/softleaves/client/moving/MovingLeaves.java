package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.vertex.PoseStack;
import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Foliage that moves around whatever goes through it. The leaves blocks that may move leave the mesh of
 * their chunk section, and are drawn here, each frame, until they are still again.
 */
public final class MovingLeaves {
    public static final MovingLeaves INSTANCE = new MovingLeaves();

    /** How far ahead of a body blocks leave the mesh, in ticks: building it again takes a few frames. */
    static final int LEAD = 3;

    /** How far ahead once a mesh has to be built again anyway, so that a walk asks for few of them. */
    private static final int FAR_LEAD = 12;

    /** Blocks go back to the mesh this much farther than any movement, in blocks, looked for this often. */
    private static final double RELEASE = 0.6;

    private static final int RELEASE_TICKS = 20;

    /** The longest frame the springs are simulated over, in seconds. */
    private static final float MAX_FRAME = 0.1F;

    /** A section shows a new mesh, whose work started then. */
    private record DisplayedMesh(long section, long startedAt) {}

    private final Queue<DisplayedMesh> displayedMeshes = new ConcurrentLinkedQueue<>();
    /** Read by the client gametests too. */
    final LeavesOutOfMesh leaves = new LeavesOutOfMesh(Util::getNanos);
    final FoliageField field = new FoliageField();
    private final Long2ObjectOpenHashMap<LeavesQuads> quads = new Long2ObjectOpenHashMap<>();
    private final FoliageMovers movers = new FoliageMovers();
    private BooleanSupplier shaderPackInUse = () -> false;
    private BlockFaces faces;
    FoliagePipeline pipeline;
    private ClientLevel level;
    private long ticks;
    private long lastFrame;

    private MovingLeaves() {}

    /** Called once by each loader, before the first frame. */
    public void setDrawing(FoliagePipeline pipeline, BlockFaces faces) {
        this.pipeline = pipeline;
        this.faces = faces;
    }

    /** Called by a loader when the player has a mod that loads shader packs: they do not draw the pipeline. */
    public void setShaderPackInUse(BooleanSupplier inUse) {
        shaderPackInUse = inUse;
    }

    /** Whether a model gives no quads for this block, left out of the mesh being built. Called by the workers. */
    public boolean isLeftOut(BlockAndTintGetter level, BlockPos pos) {
        // The mesh is built from a copy of the level. Elsewhere, the position may not even be the block's.
        boolean mesh = !(level instanceof ClientLevel)
                && !(level instanceof MovingBlockRenderState)
                && level != BlockAndTintGetter.EMPTY;
        return mesh && leaves.isHidden(pos.asLong());
    }

    /** A section shows a new mesh. May come from a worker: read before the next frame is drawn. */
    public void onMeshDisplayed(long section, long startedAt) {
        displayedMeshes.add(new DisplayedMesh(section, startedAt));
    }

    /** Called at the end of each client tick. */
    public void tick(Minecraft minecraft) {
        if (minecraft.level != level) {
            level = minecraft.level;
            displayedMeshes.clear();
            leaves.clear();
            quads.clear();
            field.clear();
            movers.clear();
        }
        if (level == null) {
            return;
        }
        ticks++;
        if (shaderPackInUse.getAsBoolean()) {
            field.clear();
            movers.clear();
            hide(LongSets.EMPTY_SET);
            return;
        }
        if (ClientEntrypoint.SETTINGS.values().get(CommonEntrypoint.MOVING_FOLIAGE)) {
            movers.find(level, minecraft.gameRenderer.mainCamera().position(), LEAD);
        } else {
            movers.clear();
        }
        LongSet hidden = leaves.hidden();
        LongSet close = reachable(LEAD, 0.0);
        if (!hidden.containsAll(close)) {
            LongSet more = reachable(FAR_LEAD, 0.0);
            more.addAll(hidden);
            hide(more);
        } else if (ticks % RELEASE_TICKS == 0) {
            LongSet kept = reachable(FAR_LEAD, RELEASE);
            kept.retainAll(hidden);
            hide(kept);
            forgetUnloaded();
        }
    }

    /** The leaves that something can move, now and within {@code lead} ticks. */
    private LongSet reachable(int lead, double slack) {
        LongSet reachable = new LongOpenHashSet();
        FoliageSearch foliage = new FoliageSearch(level);
        for (FoliageField.Spring spring : field.springs()) {
            foliage.collect(spring.at, spring.height, spring.radius + slack, reachable);
        }
        movers.collect(lead, slack, reachable);
        reachable.removeIf(this::isTranslucent);
        return reachable;
    }

    /** Leaves a resource pack or a mod makes translucent stay in the mesh: the pipeline does not blend. */
    private boolean isTranslucent(long pos) {
        return Minecraft.getInstance()
                .getModelManager()
                .getBlockStateModelSet()
                .get(level.getBlockState(BlockPos.of(pos)))
                .hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT);
    }

    private void hide(LongSet wanted) {
        if (!wanted.equals(leaves.hidden())) {
            leaves.hide(wanted).forEach(MovingLeaves::buildAgain);
        }
    }

    private static void buildAgain(long section) {
        Minecraft.getInstance()
                .levelExtractor
                .setSectionDirty(SectionPos.x(section), SectionPos.y(section), SectionPos.z(section));
    }

    /** No mesh will answer for them any more. */
    private void forgetUnloaded() {
        for (long pos : leaves.blocks().keySet().toLongArray()) {
            int x = SectionPos.blockToSectionCoord(BlockPos.getX(pos));
            int z = SectionPos.blockToSectionCoord(BlockPos.getZ(pos));
            if (!level.getChunkSource().hasChunk(x, z)) {
                leaves.forget(pos);
                quads.remove(pos);
            }
        }
    }

    /** Moves the foliage on by a frame, and submits it. */
    public void submit(SubmitNodeCollector collector, PoseStack pose) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = System.nanoTime();
        float seconds = Math.min((now - lastFrame) / 1.0E9F, MAX_FRAME);
        lastFrame = now;
        if (level == null || minecraft.level != level) {
            return;
        }
        readDisplayedMeshes();
        if (!minecraft.isPaused()) {
            movers.push(field, minecraft.getDeltaTracker(), seconds);
        }
        if (leaves.blocks().isEmpty()) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        pipeline.prepare(field, camera);
        submit(collector, pose, camera, false);
        submit(collector, pose, camera, true);
    }

    private void readDisplayedMeshes() {
        for (DisplayedMesh mesh = displayedMeshes.poll(); mesh != null; mesh = displayedMeshes.poll()) {
            if (leaves.blocks().isEmpty()) {
                continue;
            }
            if (leaves.displayed(mesh.section, mesh.startedAt)) {
                buildAgain(mesh.section);
            }
            refresh(mesh.section);
        }
    }

    /** A mesh is built again when a block, the light or the biome changes: the quads follow it. */
    private void refresh(long section) {
        FoliageSearch foliage = new FoliageSearch(level);
        for (long pos : leaves.blocks().keySet().toLongArray()) {
            if (SectionPos.blockToSection(pos) == section) {
                quads.remove(pos);
                if (!foliage.isLeaves(BlockPos.of(pos))) {
                    leaves.forget(pos);
                }
            }
        }
        quads.keySet().removeIf(pos -> !leaves.blocks().containsKey(pos));
    }

    private void submit(SubmitNodeCollector collector, PoseStack pose, Vec3 camera, boolean opaque) {
        collector.submitCustomGeometry(pose, pipeline.renderType(opaque), (at, builder) -> {
            LongIterator positions = leaves.blocks().keySet().iterator();
            while (positions.hasNext()) {
                long packed = positions.nextLong();
                LeavesOutOfMesh.Block block = leaves.blocks().get(packed);
                LeavesQuads leavesQuads = block.isDrawn() ? quadsOf(packed) : null;
                if (leavesQuads != null && leavesQuads.opaque() == opaque) {
                    BlockPos pos = BlockPos.of(packed);
                    leavesQuads.draw(builder, pos, camera, block.isOut() && field.reaches(pos));
                }
            }
        });
    }

    /** Null for a block no longer leaves, until the mesh without it is displayed. */
    private LeavesQuads quadsOf(long packed) {
        LeavesQuads known = quads.get(packed);
        if (known != null) {
            return known;
        }
        BlockPos pos = BlockPos.of(packed);
        BlockState state = level.getBlockState(pos);
        if (!new FoliageSearch(level).isLeaves(pos)) {
            return null;
        }
        LeavesQuads baked = LeavesQuads.bake(faces, level, pos, state);
        quads.put(packed, baked);
        return baked;
    }
}
