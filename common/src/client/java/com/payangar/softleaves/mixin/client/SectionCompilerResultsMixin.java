package com.payangar.softleaves.mixin.client;

import com.payangar.softleaves.client.moving.DatedMesh;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Dates the work on the mesh of a section: its results are made before any block is read. */
@Mixin(SectionCompiler.Results.class)
abstract class SectionCompilerResultsMixin implements DatedMesh {
    @Unique
    private final long softleaves$startedAt = Util.getNanos();

    @Override
    public long softleaves$startedAt() {
        return softleaves$startedAt;
    }
}
