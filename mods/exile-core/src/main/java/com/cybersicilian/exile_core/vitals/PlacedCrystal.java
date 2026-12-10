package com.cybersicilian.exile_core.vitals;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A whole crystal standing as a block, found in the world or set from the item: it glows, gives its aura
 * ({@link CrystalAura}) and breaks into its crystal. Its outline is as tall as its kind's model. */
public class PlacedCrystal extends AmethystClusterBlock implements EntityBlock {
    final Crystals.Kind kind;

    public PlacedCrystal(Crystals.Kind kind, Properties properties) {
        super(kind.height, 3, properties);
        this.kind = kind;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Crystals.ambient(kind, level, pos, random);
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
