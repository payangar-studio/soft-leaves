package com.payangar.softleaves.client.moving;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.function.LongSupplier;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;

/**
 * Which leaves blocks are left out of the mesh of their chunk section, and which ones the mod draws. A
 * mesh is built aside and displayed later: until one is known to hold a block, or not, the block is drawn
 * still over it, where a double cannot be told from the original and a hole would show.
 */
final class LeavesOutOfMesh {
    /** What stands for the start of the work on a section with nothing to draw. */
    private static final long EMPTY_MESH = 0L;

    /** Never changed once here: the workers that build the meshes read it. */
    private volatile LongOpenHashSet hidden = new LongOpenHashSet();

    private final Long2ObjectOpenHashMap<Block> blocks = new Long2ObjectOpenHashMap<>();
    private final LongSupplier clock;

    /** @param clock the one that dates the meshes, {@link Util#getNanos} */
    LeavesOutOfMesh(LongSupplier clock) {
        this.clock = clock;
    }

    /** A block asked out of the mesh, or back in it and not known to be there yet. */
    static final class Block {
        private boolean hidden;
        private long askedAt;
        private boolean askedAgain;
        private boolean drawn;
        private boolean out;

        /** Whether the mod draws it: the displayed mesh may not hold it. */
        boolean isDrawn() {
            return drawn;
        }

        /** Whether it may move: the displayed mesh does not hold it. */
        boolean isOut() {
            return out;
        }
    }

    /** Whether the mesh being built leaves this block out. Called by the workers too. */
    boolean isHidden(long pos) {
        LongOpenHashSet now = hidden;
        return !now.isEmpty() && now.contains(pos);
    }

    /** The blocks asked out of the mesh. */
    LongSet hidden() {
        return hidden;
    }

    /** The blocks on their way out, out, or on their way back. */
    Long2ObjectMap<Block> blocks() {
        return blocks;
    }

    /**
     * Leaves exactly these blocks out of the mesh.
     *
     * @return the sections to build again
     */
    LongSet hide(LongSet wanted) {
        LongOpenHashSet before = hidden;
        LongOpenHashSet next = new LongOpenHashSet(wanted);
        // First the set, then the time: the work started after it is sure to have read the set.
        hidden = next;
        long now = clock.getAsLong();
        LongOpenHashSet sections = new LongOpenHashSet();
        for (long pos : before) {
            if (!next.contains(pos)) {
                ask(pos, false, now);
                sections.add(SectionPos.blockToSection(pos));
            }
        }
        for (long pos : next) {
            if (!before.contains(pos)) {
                ask(pos, true, now);
                sections.add(SectionPos.blockToSection(pos));
            }
        }
        return sections;
    }

    private void ask(long pos, boolean hide, long now) {
        Block block = blocks.computeIfAbsent(pos, unused -> new Block());
        block.hidden = hide;
        block.askedAt = now;
        block.askedAgain = false;
        block.out = false;
    }

    /**
     * A section shows a new mesh.
     *
     * @param startedAt when the work on that mesh started
     * @return whether that mesh is older than what was asked, and the section has to be built again
     */
    boolean displayed(long section, long startedAt) {
        boolean late = false;
        var entries = blocks.long2ObjectEntrySet().fastIterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            if (SectionPos.blockToSection(entry.getLongKey()) != section) {
                continue;
            }
            Block block = entry.getValue();
            boolean empty = startedAt == EMPTY_MESH;
            boolean answers = !empty && startedAt - block.askedAt >= 0;
            // An empty mesh has no date. Asked for twice, it is the one asked for: every face is culled.
            boolean stillEmpty = empty && block.askedAgain;
            if ((answers || stillEmpty) && !block.hidden) {
                entries.remove();
                continue;
            }
            block.drawn = true;
            block.out = block.hidden && (answers || empty);
            block.askedAgain = empty && !block.out;
            late |= !answers && !block.out;
        }
        return late;
    }

    /** The block is no longer leaves: nothing is left to draw nor to hide. */
    void forget(long pos) {
        blocks.remove(pos);
        if (hidden.contains(pos)) {
            LongOpenHashSet next = new LongOpenHashSet(hidden);
            next.remove(pos);
            hidden = next;
        }
    }

    void clear() {
        blocks.clear();
        hidden = new LongOpenHashSet();
    }
}
