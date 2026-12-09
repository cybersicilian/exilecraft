package com.hbm.ntm.rbmk;

import com.hbm.ntm.rbmk.sim.ColumnType;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An RBMK column (upstream {@code RBMKBase} and its kinds), one block per {@link ColumnType}. Columns stand in a grid
 * inside the biological shield, each under a lid ({@link LidBlock}) or, for a boiler, a Create fluid tank. What a
 * column holds is reached through its lid. Broken, it drops what it holds.
 */
public final class ColumnBlock extends BaseEntityBlock {
    public final ColumnType type;

    public ColumnBlock(ColumnType type, Properties props) {
        super(props);
        this.type = type;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(p -> new ColumnBlock(type, p)); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ColumnBlockEntity(pos, state); }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof ColumnBlockEntity column) column.dropContents(level, pos);
        super.onRemove(state, level, pos, now, moved);
    }
}
