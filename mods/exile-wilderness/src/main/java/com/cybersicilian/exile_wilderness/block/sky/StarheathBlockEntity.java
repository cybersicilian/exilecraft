package com.cybersicilian.exile_wilderness.block.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Per-plant harvest history persists even when the chunk is unloaded through dawn. */
public class StarheathBlockEntity extends BlockEntity {
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE, ExileWilderness.MODID);
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StarheathBlockEntity>> TYPE =
            TYPES.register("starheath", () -> BlockEntityType.Builder.of(StarheathBlockEntity::new, SkyBlocks.STARHEATH.get()).build(null));
    private long pickedNight = Long.MIN_VALUE;

    public static void register(IEventBus bus) { TYPES.register(bus); }

    public StarheathBlockEntity(BlockPos pos, BlockState state) { super(TYPE.get(), pos, state); }

    public boolean available(long dayTime) { return pickedNight != Math.floorDiv(dayTime, 24000L); }

    public void pick(long dayTime) {
        pickedNight = Math.floorDiv(dayTime, 24000L);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("PickedNight", pickedNight);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pickedNight = tag.contains("PickedNight") ? tag.getLong("PickedNight") : Long.MIN_VALUE;
    }
}
