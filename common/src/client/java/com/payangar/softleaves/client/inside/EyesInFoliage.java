package com.payangar.softleaves.client.inside;

import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.foliage.FoliageShade;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterable;
import it.unimi.dsi.fastutil.longs.LongIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** How far the eyes are in foliage, followed each frame. Nothing here jumps, even when the eyes do. */
public final class EyesInFoliage {
    public static final EyesInFoliage INSTANCE = new EyesInFoliage();

    /** Foliage closes around the eyes over this depth, in blocks. */
    private static final float ENTRY_DEPTH = 0.5F;

    /**
     * Before the eyes are in, the faces in their way vanish between these distances, in blocks, and the heart of
     * foliage behind them lights up as they do. Closer than the leaves over a player who passes under.
     */
    private static final float GONE_AT = 0.1F;

    private static final float WHOLE_AT = 0.35F;

    /** The leaves of the edges of the screen are all there this deep, in blocks: as soon as the head goes in. */
    private static final float FRAMED_DEPTH = 0.15F;

    /** How long each takes to follow the eyes, in seconds. */
    private static final float ENTRY_SECONDS = 0.12F;

    private static final float DEPTH_SECONDS = 0.35F;
    /** They come faster than they go: the other way around, they would trail behind on the way through a tree. */
    private static final float FRAMING_SECONDS = 0.04F;

    private static final float UNFRAMING_SECONDS = 0.15F;
    private static final float LIT_SECONDS = 0.08F;
    private static final float PARTING_SECONDS = 0.15F;

    /** A block opens at once, or a fall would bring its faces against the eyes, but may close all of a sudden. */
    private static final float CLOSING_SECONDS = 0.15F;

    /** Foliage brakes the eyes within a few ticks: their entry speed is felt this much longer. */
    private static final float MOMENTUM_SECONDS = 0.3F;

    /** At this speed, in blocks per second, leaves part half as much as they can. */
    private static final float HALF_PARTING_SPEED = 3.0F;

    /** Less than this is nothing. */
    private static final float LEAST = 0.004F;

    /** Farther from the eyes than this, the middle of a block and all of its leaves look as from outside. */
    private static final double AROUND = 2.9;

    /** So do the blocks with this much open air between them and the eyes, in blocks. */
    private static final float GAP = 1.0F;

    private float entered;
    private float framed;
    private float deep;
    private float lit;
    private float momentum;
    private float parting;
    private Long2FloatOpenHashMap openings = new Long2FloatOpenHashMap();

    EyesInFoliage() {}

    public void clear() {
        entered = 0.0F;
        framed = 0.0F;
        deep = 0.0F;
        lit = 0.0F;
        momentum = 0.0F;
        parting = 0.0F;
        openings = new Long2FloatOpenHashMap();
    }

    /**
     * Follows the eyes for a frame.
     *
     * @param speed of the player, in blocks per second
     */
    public void advance(FoliageSearch foliage, Vec3 eyes, float speed, float seconds) {
        float depth = foliage.depthOf(eyes);
        float in = (float) Mth.smoothstep(Math.min(1.0F, depth / ENTRY_DEPTH));
        float behind = (WHOLE_AT - (float) foliage.distanceTo(eyes, WHOLE_AT)) / (WHOLE_AT - GONE_AT);
        entered = follow(entered, in, seconds, ENTRY_SECONDS);
        float frame = (float) Mth.smoothstep(Math.min(1.0F, depth / FRAMED_DEPTH));
        framed = follow(framed, frame, seconds, frame > framed ? FRAMING_SECONDS : UNFRAMING_SECONDS);
        deep = follow(deep, Math.min(1.0F, depth / FoliageShade.DARK_DEPTH), seconds, DEPTH_SECONDS);
        lit = follow(lit, (float) Mth.smoothstep(Math.min(1.0F, behind)), seconds, LIT_SECONDS);
        momentum = Math.max(speed, momentum * (float) Math.exp(-seconds / MOMENTUM_SECONDS));
        parting = follow(parting, momentum / (momentum + HALF_PARTING_SPEED), seconds, PARTING_SECONDS);
    }

    private static float follow(float value, float target, float seconds, float delay) {
        float next = Mth.lerp(1.0F - (float) Math.exp(-seconds / delay), value, target);
        return target == 0.0F && next < LEAST ? 0.0F : next;
    }

    /** From 0, out of foliage, to 1, closed around the eyes. */
    public float entered() {
        return entered;
    }

    /** From 0 to 1, how much of the leaves of the edges of the screen shows. */
    public float framed() {
        return framed;
    }

    /** From 0, at the edge of foliage, to 1, far from open air. */
    public float deep() {
        return deep;
    }

    /** From 0, still, to 1: how far speed parts the leaves. */
    public float parting() {
        return parting;
    }

    /** From 0 to 1, how much the leaves right around the eyes light up. Farther away, the heart stays dark. */
    public float glow() {
        return lit;
    }

    /** The faces of the blocks closer to the eyes than this vanish, in blocks. */
    public float goneWithin(boolean thirdPerson) {
        return Mth.lerp(entered, GONE_AT, thirdPerson ? 0.4F : 0.3F);
    }

    /** The faces of the blocks farther from the eyes than this are whole: those a player passes under always are. */
    public float wholeFrom(boolean thirdPerson) {
        return Mth.lerp(entered, WHOLE_AT, thirdPerson ? 2.4F : 0.9F);
    }

    /** Follows for a frame how far the blocks out of the mesh open. */
    public void open(FoliageSearch foliage, LongIterable blocks, Vec3 eyes, float seconds) {
        Long2FloatOpenHashMap opened = new Long2FloatOpenHashMap();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (LongIterator positions = blocks.iterator(); positions.hasNext(); ) {
            long pos = positions.nextLong();
            float target = opening(foliage, at.set(pos), eyes);
            // Breaking the leaves before the eyes puts open air before those behind.
            float opening = Math.max(target, follow(openings.get(pos), target, seconds, CLOSING_SECONDS));
            if (opening > 0.0F) {
                opened.put(pos, opening);
            }
        }
        openings = opened;
    }

    /** From 0, as from outside, to 1: how far a block opens around the eyes. */
    public float openingOf(long pos) {
        return openings.get(pos);
    }

    /** How far a block should open, as it belongs to the same foliage as the eyes. */
    static float opening(FoliageSearch foliage, BlockPos pos, Vec3 eyes) {
        Vec3 middle = Vec3.atCenterOf(pos);
        if (middle.distanceToSqr(eyes) >= AROUND * AROUND) {
            return 0.0F;
        }
        return sameFoliage(foliage, pos, eyes);
    }

    /** From 0, across open air, to 1: how much a block belongs to the same foliage as the eyes. */
    public static float sameFoliage(FoliageSearch foliage, BlockPos pos, Vec3 eyes) {
        float air = (float) foliage.airBetween(eyes, Vec3.atCenterOf(pos));
        return 1.0F - (float) Mth.smoothstep(Math.min(1.0F, air / GAP));
    }

    /** Whether the outline of the block aimed at is left out: it would be a cube around the eyes. */
    public boolean hidesOutline(BlockState aimedAt) {
        return entered >= 0.5F && aimedAt.getBlock() instanceof LeavesBlock;
    }

    static boolean isFirstPerson() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.options.getCameraType().isFirstPerson()
                && minecraft.player != null
                && !minecraft.player.isSpectator();
    }
}
