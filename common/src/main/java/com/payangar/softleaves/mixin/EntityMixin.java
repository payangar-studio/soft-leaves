package com.payangar.softleaves.mixin;

import com.payangar.softleaves.foliage.FoliagePassage;
import com.payangar.softleaves.foliage.FoliageTraveler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Gives each entity the state of its passage through foliage, created on its first leaves block. */
@Mixin(Entity.class)
abstract class EntityMixin implements FoliageTraveler {
    @Unique
    private FoliagePassage softleaves$passage;

    @Override
    public void softleaves$insideFoliage(BlockState state, Level level, BlockPos pos) {
        if (softleaves$passage == null) {
            softleaves$passage = new FoliagePassage();
        }
        softleaves$passage.tick((Entity) (Object) this, state, level, pos);
    }
}
