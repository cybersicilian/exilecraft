package com.cybersicilian.exile_wilderness.block.reef;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An urchin: pricks what treads on it. Broken open it gives roe. */
public final class UrchinBlock extends ReefGrowthBlock {
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 9, 13);

    public UrchinBlock(Properties properties) { super(properties); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity && !(entity instanceof WaterAnimal)) {
            entity.hurt(level.damageSources().cactus(), 1);
        }
    }
}
