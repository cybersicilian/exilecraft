package com.cybersicilian.exile.compat.benches;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.compat.ExileCompat;
import earth.terrarium.handcrafted.common.blocks.BenchBlock;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.registries.RegisterEvent;

@KeepsState.Exempt("Cosmetic only: the cushion's colour on a bench, left to the benches mod's own drops (#3390).")
public final class BenchCushion extends BlockEntity {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "bench_cushion");
    public static final ModelProperty<OptionalColorProperty> COLOR = new ModelProperty<>();
    public static final String TAG = "color";
    private static BlockEntityType<BenchCushion> type;
    private OptionalColorProperty color = OptionalColorProperty.NONE;

    public BenchCushion(BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void register(RegisterEvent event) {
        event.register(BuiltInRegistries.BLOCK_ENTITY_TYPE.key(), registry -> {
            Block[] benches = BuiltInRegistries.BLOCK.stream().filter(CompactBench.class::isInstance).toArray(Block[]::new);
            type = BlockEntityType.Builder.of(BenchCushion::new, benches).build(null);
            registry.register(ID, type);
        });
    }

    public OptionalColorProperty color() { return color; }

    public void setColor(OptionalColorProperty next) {
        color = next;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(TAG, color.getSerializedName());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        color = BenchBlock.COLOR.getValue(tag.getString(TAG))
                .orElse(OptionalColorProperty.NONE);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        refreshClient();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) refreshClient();
    }

    private void refreshClient() {
        requestModelDataUpdate();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }

    @Override
    public ModelData getModelData() { return ModelData.builder().with(COLOR, color).build(); }
}
