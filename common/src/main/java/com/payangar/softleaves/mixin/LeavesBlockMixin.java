package com.payangar.softleaves.mixin;

import com.payangar.softleaves.foliage.FoliageTraveler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Makes leaves passable, on the block: optimisation mods replace vanilla's collision iterator, but
 * all of them ask the block. The outline is untouched, so leaves can still be targeted, and so is
 * the inside shape, which makes {@code entityInside} fire.
 */
@Mixin(LeavesBlock.class)
abstract class LeavesBlockMixin extends Block {
    private LeavesBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Without a mover, vanilla asks whether the block fills its cube, and caches the answer for
        // ambient occlusion, the falling-leaf particles and the heightmap of the weather: it stays
        // the vanilla cube. Anything that moves gets through, the third-person camera included.
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() == null) {
            return super.getCollisionShape(state, level, pos, context);
        }
        return Shapes.empty();
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        ((FoliageTraveler) entity).softleaves$insideFoliage(state, level, pos);
    }
}
