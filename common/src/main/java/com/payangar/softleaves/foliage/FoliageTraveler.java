package com.payangar.softleaves.foliage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Implemented by every entity, through {@code EntityMixin}: it remembers its passage through foliage. */
public interface FoliageTraveler {
    /** Called for each leaves block the entity is inside of, possibly several times a tick. */
    void softleaves$insideFoliage(BlockState state, Level level, BlockPos pos);
}
