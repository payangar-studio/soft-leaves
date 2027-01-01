package com.payangar.softleaves.mixin;

import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** One of the movements an entity made in a tick, as the game records them for the blocks it goes through. */
@Mixin(targets = "net.minecraft.world.entity.Entity$Movement")
public interface EntityMovementAccessor {
    @Accessor("from")
    Vec3 softleaves$getFrom();

    @Accessor("to")
    Vec3 softleaves$getTo();
}
