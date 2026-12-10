package com.cybersicilian.exile_core.vitals;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A whole crystal standing as a block: set from the item, or grown from a shard. It glows and gives its aura
 * ({@link CrystalAura}). {@link #GROWN} marks one that grew, which also breaks into a shard (its loot table), so a
 * crystal set from the item gives back only itself.
 */
public class PlacedCrystal extends AmethystClusterBlock implements EntityBlock {
    public static final BooleanProperty GROWN = BooleanProperty.create("grown");
    final Crystals.Kind kind;

    public PlacedCrystal(Crystals.Kind kind, Crystals.Stage stage, Properties properties) {
        super(stage.height, stage.offset, properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(GROWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GROWN);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Crystals.ambient(kind, level, pos, random, 1f);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CrystalAura(pos, state); }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != Crystals.AURA.get()) return null;
        return (l, p, s, be) -> CrystalAura.tick(l, p, s, (CrystalAura) be);
    }
}
