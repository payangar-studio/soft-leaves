package com.payangar.softleaves.client.inside;

import com.payangar.softleaves.client.foliage.FoliageSearch;
import com.payangar.softleaves.client.foliage.FoliageShade;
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

    /** The heart of foliage lights up, and turns into a heap, from this distance. */
    private static final float LIT_FROM = 0.7F;

    /** How long each takes to follow the eyes, in seconds. */
    private static final float ENTRY_SECONDS = 0.12F;

    private static final float DEPTH_SECONDS = 0.35F;
    private static final float LIT_SECONDS = 0.08F;
    private static final float PARTING_SECONDS = 0.15F;

    /** Foliage brakes the eyes within a few ticks: their entry speed is felt this much longer. */
    private static final float MOMENTUM_SECONDS = 0.3F;

    /** At this speed, in blocks per second, leaves part half as much as they can. */
    private static final float HALF_PARTING_SPEED = 3.0F;

    /** Less than this is nothing. */
    private static final float LEAST = 0.004F;

    /** Farther from the eyes than this, the middle of a block and all of its leaves look as from outside. */
    private static final double AROUND = 3.3;

    private float entered;
    private float deep;
    private float lit;
    private float momentum;
    private float parting;

    EyesInFoliage() {}

    public void clear() {
        entered = 0.0F;
        deep = 0.0F;
        lit = 0.0F;
        momentum = 0.0F;
        parting = 0.0F;
    }

    /**
     * Follows the eyes for a frame.
     *
     * @param speed of the player, in blocks per second
     */
    public void advance(FoliageSearch foliage, Vec3 eyes, float speed, float seconds) {
        float depth = foliage.depthOf(eyes);
        float in = (float) Mth.smoothstep(Math.min(1.0F, depth / ENTRY_DEPTH));
        float near = 1.0F;
        if (depth == 0.0F) {
            near = (float) Mth.smoothstep(1.0F - (float) foliage.distanceTo(eyes, LIT_FROM) / LIT_FROM);
        }
        entered = follow(entered, in, seconds, ENTRY_SECONDS);
        deep = follow(deep, Math.min(1.0F, depth / FoliageShade.DARK_DEPTH), seconds, DEPTH_SECONDS);
        lit = follow(lit, near, seconds, LIT_SECONDS);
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

    /** From 0, at the edge of foliage, to 1, far from open air. */
    public float deep() {
        return deep;
    }

    /** From 0, still, to 1: how far speed parts the leaves. */
    public float parting() {
        return parting;
    }

    /** From 0 to 1, how much the leaves around the eyes light up: vanilla never shows the heart, almost black. */
    public float glow() {
        // Before the faces that hide it vanish: the view would darken, then light up again.
        return Math.min(1.0F, 2.0F * lit);
    }

    /** From 0 to 1, how much of the heap shows, which replaces the faces around the eyes. */
    public float heap() {
        return isFirstPerson() ? lit : 0.0F;
    }

    /** The faces of the blocks closer to the eyes than this vanish, in blocks. */
    public float goneWithin(boolean thirdPerson) {
        return Mth.lerp(parted(), 0.2F, thirdPerson ? 0.4F : 0.8F);
    }

    /** The faces of the blocks farther from the eyes than this are whole. */
    public float wholeFrom(boolean thirdPerson) {
        return Mth.lerp(parted(), 0.6F, thirdPerson ? 2.4F : 1.7F + 0.6F * parting);
    }

    private float parted() {
        return Math.max(entered, 0.6F * lit);
    }

    /** Whether a block is close enough to the eyes to look different from inside. */
    public boolean isAround(BlockPos pos, Vec3 eyes) {
        return lit > 0.0F && Vec3.atCenterOf(pos).distanceToSqr(eyes) < AROUND * AROUND;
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
