package com.payangar.softleaves.client.moving;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.inside.EyesInFoliage;
import com.payangar.softleaves.client.inside.FoliageSight;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Foliage that moves around whatever goes through it, and opens around the eyes and before the body. The
 * leaves blocks concerned leave the mesh of their chunk section, and are drawn here, each frame, until they
 * are as in the mesh again.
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

    /** The leaves this close to the eyes, in blocks, leave the mesh: beyond all that {@link EyesInFoliage} changes. */
    private static final double EYES_REACH = 2.2;

    /** They do when foliage is this close to the eyes, to be out of it before the eyes are in. */
    private static final double EYES_NEAR = 1.0;

    /** Farther than this in a tick, in blocks, the eyes are elsewhere. */
    private static final double EYES_JUMP = FoliageMovers.MAX_SPEED;

    /** The longest frame the springs are simulated over, in seconds. */
    private static final float MAX_FRAME = 0.1F;

    /** Of the vertices of the shadows, to start with. */
    private static final int SHADOW_BYTES = 1 << 18;

    /** A section shows a new mesh, whose work started then. */
    private record DisplayedMesh(long section, long startedAt) {}

    private final Queue<DisplayedMesh> displayedMeshes = new ConcurrentLinkedQueue<>();
    /** Read by the client gametests too. */
    final LeavesOutOfMesh leaves = new LeavesOutOfMesh(Util::getNanos);
    final FoliageField field = new FoliageField();
    private final Long2ObjectOpenHashMap<LeavesQuads> quads = new Long2ObjectOpenHashMap<>();
    private final OuterFaces outerFaces = new OuterFaces();
    private final FoliageMovers movers = new FoliageMovers();
    private final EyesInFoliage eyes = EyesInFoliage.INSTANCE;
    /** Read by the client gametests too. */
    final FoliageSight sight = new FoliageSight();
    private Vec3 lastEyes = Vec3.ZERO;
    /** Where the eyes go, in blocks per tick. */
    private Vec3 eyesSpeed = Vec3.ZERO;
    private ShaderPacks shaderPacks = ShaderPacks.NONE;
    private @Nullable TerrainEffects terrainEffects;
    /** Whether the quads kept hold the ambient occlusion apart. */
    private boolean separateOcclusion;
    private StagedVertexBuffer shadowBuffer;
    /** Read by the client gametests too. */
    BlockFaces faces;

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

    /** Called by a loader when the player has a mod that loads shader packs. */
    public void setShaderPacks(ShaderPacks packs) {
        shaderPacks = packs;
        packs.onShadows(this::drawShadows);
    }

    /** Called by a loader when the player has a mod with effects on the terrain. */
    public void setTerrainEffects(TerrainEffects effects) {
        terrainEffects = effects;
    }

    /** Whether a model gives no quads for this block, left out of the mesh being built. Called by the workers. */
    public boolean isLeftOut(BlockAndTintGetter level, BlockPos pos) {
        // The mesh is built from a copy of the level. Elsewhere, the position may not even be the block's.
        boolean mesh = !(level instanceof ClientLevel)
                && !(level instanceof MovingBlockRenderState)
                && level != BlockAndTintGetter.EMPTY;
        return mesh && leaves.isHidden(pos.asLong());
    }

    /** Whether the block is drawn here only. */
    public boolean isOutOfMesh(BlockPos pos) {
        LeavesOutOfMesh.Block block = leaves.blocks().get(pos.asLong());
        return block != null && block.isOut();
    }

    /** A section shows a new mesh. May come from a worker: read before the next frame is drawn. */
    public void onMeshDisplayed(long section, long startedAt) {
        displayedMeshes.add(new DisplayedMesh(section, startedAt));
    }

    /** From the title screen on, for the first leaves that move not to wait for the shaders. */
    private void followTerrainEffects() {
        if (terrainEffects != null && Minecraft.getInstance().isGameLoadFinished()) {
            terrainEffects.giveTo(pipeline);
        }
    }

    /** Called at the end of each client tick. */
    public void tick(Minecraft minecraft) {
        followTerrainEffects();
        if (minecraft.level != level) {
            level = minecraft.level;
            displayedMeshes.clear();
            leaves.clear();
            quads.clear();
            outerFaces.clear();
            field.clear();
            movers.clear();
            sight.clear();
            eyes.clear();
        }
        if (level == null) {
            return;
        }
        ticks++;
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        eyesSpeed = camera.distanceTo(lastEyes) > EYES_JUMP ? Vec3.ZERO : camera.subtract(lastEyes);
        lastEyes = camera;
        if (ClientEntrypoint.SETTINGS.values().get(CommonEntrypoint.MOVING_FOLIAGE)) {
            movers.find(level, camera, LEAD);
        } else {
            movers.clear();
        }
        Vec3 body = bodyInSight(minecraft);
        if (body == null) {
            sight.clear();
            outerFaces.find(new FoliageSearch(level), camera, this::isTranslucent);
        } else {
            outerFaces.clear();
            sight.find(new FoliageSearch(level), camera, body);
        }
        LongSet hidden = leaves.hidden();
        LongSet close = reachable(LEAD, 0.0, body);
        if (!hidden.containsAll(close)) {
            LongSet more = reachable(FAR_LEAD, 0.0, body);
            more.addAll(hidden);
            hide(more);
        } else if (ticks % RELEASE_TICKS == 0) {
            LongSet kept = reachable(FAR_LEAD, RELEASE, body);
            kept.retainAll(hidden);
            hide(kept);
            forgetUnloaded();
        }
    }

    /** In third person, the middle of the body the camera follows. */
    private static @Nullable Vec3 bodyInSight(Minecraft minecraft) {
        Entity body = minecraft.getCameraEntity();
        if (body == null || !minecraft.gameRenderer.mainCamera().isDetached()) {
            return null;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return body.getPosition(partial).add(0.0, body.getBbHeight() * 0.5, 0.0);
    }

    /** The leaves that something can move or open, now and within {@code lead} ticks. */
    private LongSet reachable(int lead, double slack, @Nullable Vec3 body) {
        LongSet reachable = new LongOpenHashSet();
        FoliageSearch foliage = new FoliageSearch(level);
        for (FoliageField.Spring spring : field.springs()) {
            foliage.collect(spring.at, spring.height, spring.radius + slack, reachable);
        }
        movers.collect(lead, slack, reachable);
        if (body != null) {
            sight.collect(lastEyes, body, lead > LEAD, slack, reachable);
        }
        int steps = 1 + (int) (eyesSpeed.length() * lead);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = lastEyes.add(eyesSpeed.scale((double) lead * i / steps));
            double near = EYES_NEAR + slack;
            if (foliage.distanceTo(at, near) < near) {
                foliage.collect(at, 0.0, EYES_REACH + slack, reachable);
            }
        }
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
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        Vec3 body = bodyInSight(minecraft);
        float speed = minecraft.player == null
                ? 0.0F
                : (float) (FoliageMovers.speedOf(minecraft.player).length() * FoliageMovers.TICKS_PER_SECOND);
        eyes.advance(new FoliageSearch(level), camera, speed, seconds);
        if (body != null) {
            sight.advance(camera, seconds);
        } else {
            eyes.open(new FoliageSearch(level), leaves.blocks().keySet(), camera, seconds);
        }
        if (leaves.blocks().isEmpty()) {
            return;
        }
        if (shaderPacks.inUse()) {
            pipeline.followTerrainSampler();
            pipeline.placePack(camera);
            FoliageView view = view(camera, body);
            submitToPack(collector, pose, view, false);
            submitToPack(collector, pose, view, true);
            submitOuterFacesToPack(collector, pose, view);
            return;
        }
        followTerrainEffects();
        pipeline.prepare(field, eyes, camera, body);
        submit(collector, pose, camera, false);
        submit(collector, pose, camera, true);
        if (body == null) {
            collector.submitCustomGeometry(
                    pose,
                    pipeline.renderType(false),
                    (at, builder) -> forEachOuterFace(
                            camera,
                            (leavesQuads, pos, shown) -> leavesQuads.drawFromWithin(builder, pos, camera, shown)));
        }
    }

    private void submitOuterFacesToPack(SubmitNodeCollector collector, PoseStack pose, FoliageView view) {
        if (view.sight() != null) {
            return;
        }
        collector.submitCustomGeometry(pose, pipeline.packRenderType(false), (at, builder) -> {
            PackLeaves pack = new PackLeaves(builder, view, true, true);
            BlockPos origin = BlockPos.containing(view.camera());
            forEachOuterFace(view.camera(), (leavesQuads, pos, shown) -> {
                shaderPacks.beginBlock(builder, level.getBlockState(pos), pos.subtract(origin));
                pack.drawFromWithin(leavesQuads, pos, shown);
            });
            shaderPacks.endBlock(builder);
        });
    }

    private void forEachOuterFace(Vec3 camera, OuterFaces.Drawing drawing) {
        outerFaces.forEach(new FoliageSearch(level), eyes, camera, this::bake, drawing);
    }

    private FoliageView view(Vec3 camera, @Nullable Vec3 body) {
        boolean thirdPerson = body != null;
        return new FoliageView(
                field,
                camera,
                eyes.glow(),
                thirdPerson ? body.subtract(camera).toVector3f() : null,
                eyes.goneWithin(thirdPerson),
                eyes.wholeFrom(thirdPerson));
    }

    private void submitToPack(SubmitNodeCollector collector, PoseStack pose, FoliageView view, boolean opaque) {
        collector.submitCustomGeometry(pose, pipeline.packRenderType(opaque), (at, builder) ->
                forEachDrawn(builder, view.camera(), (leavesQuads, pos, out) -> {
                    // The faces that thin out have holes, whatever the graphics options do to the others.
                    PackLeaves pack = new PackLeaves(builder, view, leavesQuads.opaque() == opaque, !opaque);
                    float opening = out ? openingOf(pos) : 0.0F;
                    if (opening > 0.0F || out && field.reaches(pos)) {
                        pack.drawMoved(leavesQuads, pos, opening);
                    } else {
                        pack.drawStill(leavesQuads, pos);
                    }
                }));
    }

    /** In the pass of a shader pack that draws what the sun sees: the blocks out of the mesh are not in it. */
    private void drawShadows(Vec3 camera) {
        if (level == null || Minecraft.getInstance().level != level || !shaderPacks.inUse()) {
            return;
        }
        readDisplayedMeshes();
        if (leaves.blocks().isEmpty()) {
            return;
        }
        pipeline.followTerrainSampler();
        pipeline.placePack(camera);
        if (shadowBuffer == null) {
            shadowBuffer = new StagedVertexBuffer(() -> "Soft Leaves shadows", SHADOW_BYTES);
        }
        RenderType renderType = pipeline.packRenderType(false);
        StagedVertexBuffer.Draw draw = shadowBuffer.appendDraw(renderType.format(), renderType.primitiveTopology());
        VertexConsumer builder = shadowBuffer.getVertexBuilder(draw);
        FoliageView view = view(camera, null);
        PackLeaves pack = new PackLeaves(builder, view, true, false);
        forEachDrawn(builder, camera, (leavesQuads, pos, out) -> {
            float opening = out ? openingOf(pos) : 0.0F;
            if (opening > 0.0F || out && field.reaches(pos)) {
                pack.drawMovedShadow(leavesQuads, pos, opening);
            } else {
                pack.drawStill(leavesQuads, pos);
            }
        });
        shadowBuffer.requestIndexCount(draw);
        shadowBuffer.upload();
        StagedVertexBuffer.ExecuteInfo info = shadowBuffer.getExecuteInfo(draw);
        if (info != null) {
            PreparedRenderType prepared = renderType.prepare();
            RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            try (RenderPass pass = RenderSystem.getDevice()
                    .createCommandEncoder()
                    .createRenderPass(
                            () -> "Soft Leaves shadows",
                            target.getColorTextureView(),
                            Optional.empty(),
                            target.getDepthTextureView(),
                            OptionalDouble.empty())) {
                prepared.drawFromBuffer(info, pass);
            }
        }
        shadowBuffer.endFrame();
    }

    private interface Drawing {
        void draw(LeavesQuads quads, BlockPos pos, boolean out);
    }

    /** For a shader pack: each block to draw, named to it. */
    private void forEachDrawn(VertexConsumer builder, Vec3 camera, Drawing drawing) {
        BlockPos origin = BlockPos.containing(camera);
        for (long packed : leaves.blocks().keySet().toLongArray()) {
            LeavesOutOfMesh.Block block = leaves.blocks().get(packed);
            LeavesQuads leavesQuads = block.isDrawn() ? quadsOf(packed) : null;
            if (leavesQuads != null) {
                BlockPos pos = BlockPos.of(packed);
                shaderPacks.beginBlock(builder, level.getBlockState(pos), pos.subtract(origin));
                drawing.draw(leavesQuads, pos, block.isOut());
            }
        }
        shaderPacks.endBlock(builder);
    }

    private void readDisplayedMeshes() {
        if (separateOcclusion != (shaderPacks.inUse() && shaderPacks.separatesOcclusion())) {
            separateOcclusion = !separateOcclusion;
            quads.clear();
            outerFaces.clear();
        }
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
        outerFaces.refresh(section);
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
                if (leavesQuads != null) {
                    draw(leavesQuads, builder, BlockPos.of(packed), camera, block.isOut(), opaque);
                }
            }
        });
    }

    private void draw(
            LeavesQuads leavesQuads, VertexConsumer builder, BlockPos pos, Vec3 camera, boolean out, boolean opaque) {
        float opening = out ? openingOf(pos) : 0.0F;
        if (leavesQuads.opaque() == opaque) {
            if (opening > 0.0F || out && field.reaches(pos)) {
                leavesQuads.draw(builder, pos, camera, opening);
            } else {
                leavesQuads.drawStill(builder, pos, camera);
            }
        }
    }

    /** From 0 to 1, how far a block opens: around the eyes, or before the body in third person. */
    private float openingOf(BlockPos pos) {
        return Minecraft.getInstance().gameRenderer.mainCamera().isDetached()
                ? sight.opening(pos.asLong())
                : eyes.openingOf(pos.asLong());
    }

    /** Null for a block no longer leaves, until the mesh without it is displayed. */
    private LeavesQuads quadsOf(long packed) {
        LeavesQuads known = quads.get(packed);
        if (known != null) {
            return known;
        }
        LeavesQuads baked = bake(packed);
        if (baked != null) {
            quads.put(packed, baked);
        }
        return baked;
    }

    /** Null for a block no longer leaves. */
    private @Nullable LeavesQuads bake(long packed) {
        BlockPos pos = BlockPos.of(packed);
        BlockState state = level.getBlockState(pos);
        return new FoliageSearch(level).isLeaves(pos)
                ? LeavesQuads.bake(faces, level, pos, state, separateOcclusion)
                : null;
    }
}
