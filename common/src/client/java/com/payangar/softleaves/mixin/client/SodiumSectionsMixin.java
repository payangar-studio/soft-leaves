package com.payangar.softleaves.mixin.client;

import com.payangar.softleaves.client.moving.MovingLeaves;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import java.util.List;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the same as {@link SectionOcclusionGraphMixin} with Sodium, which draws the sections its own way.
 * It dates a mesh with the number of the frame that asked for it: the time of each is kept here.
 */
@Pseudo
@Mixin(value = RenderSectionManager.class, remap = false)
abstract class SodiumSectionsMixin {
    /** Far more than a mesh takes to be built. */
    @Unique
    private static final int SOFTLEAVES$FRAMES = 4096;

    @Unique
    private final Int2LongLinkedOpenHashMap softleaves$frames = new Int2LongLinkedOpenHashMap();

    @Inject(method = "createRebuildTask", at = @At("HEAD"))
    private void softleaves$dateFrame(
            RenderSection section, int frame, boolean blocking, CallbackInfoReturnable<ChunkBuilderMeshingTask> cir) {
        softleaves$frames.putIfAbsent(frame, Util.getNanos());
        if (softleaves$frames.size() > SOFTLEAVES$FRAMES) {
            softleaves$frames.removeFirstLong();
        }
    }

    @Inject(method = "updateWithResult", at = @At("HEAD"))
    private void softleaves$onMeshDisplayed(
            Viewport viewport,
            RenderSection section,
            ChunkBuildOutput output,
            List<RenderSection> sections,
            CallbackInfoReturnable<Integer> cir) {
        int frame = softleaves$frames.containsKey(output.submitTime)
                ? output.submitTime
                : softleaves$frames.firstIntKey();
        MovingLeaves.INSTANCE.onMeshDisplayed(section.getPosition().asLong(), softleaves$frames.get(frame));
    }
}
