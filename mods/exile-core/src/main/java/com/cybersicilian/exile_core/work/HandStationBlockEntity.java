package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** How a {@link HandStationBlock} stands: the cut so far, the jaws, the dust under it. Saved, so it looks the same after a reload. */
@KeepsState.Exempt("keeps only how the station's parts stand, for the piece on it, which drops")
public final class HandStationBlockEntity extends FixtureBlockEntity {
    HandStationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int parts) { super(type, pos, state, parts); }

    /** Registers {@code station}'s block entity under its own name. */
    public static Supplier<BlockEntityType<HandStationBlockEntity>> type(DeferredRegister<BlockEntityType<?>> types,
                                                                         DeferredBlock<? extends HandStationBlock> station) {
        return types.register(station.getId().getPath(), () -> BlockEntityType.Builder.of(
                (pos, state) -> (HandStationBlockEntity) station.get().newBlockEntity(pos, state), station.get()).build(null));
    }

    /** Sets where a part of the station at {@code pos} stands and keeps it. */
    public static void set(Level level, BlockPos pos, int part, float share) {
        if (!(level.getBlockEntity(pos) instanceof HandStationBlockEntity be)) return;
        be.parts().set(be, part, share);
        be.setChanged();
    }

    /** Adds to what lies about the station (dust, chips), up to a full heap. */
    public static void heap(Level level, BlockPos pos, int part, float more) {
        if (level.getBlockEntity(pos) instanceof HandStationBlockEntity be) set(level, pos, part, Math.min(1, be.parts().target(part) + more));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        parts().write(tag);
    }
}
