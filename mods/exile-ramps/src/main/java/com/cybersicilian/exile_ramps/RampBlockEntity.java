package com.cybersicilian.exile_ramps;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Which stairs a ramp piece is made of, and which cells were laid with it ({@link RampUnit}). Every piece keeps its
 * own copy, so each renders and breaks on its own. The material travels on the item as {@link RampRegistry#MATERIAL} and back through the loot table's
 * {@code copy_components}.
 */
public class RampBlockEntity extends BlockEntity {
    /** The material, for the client model (read by {@code RampModels}). */
    public static final ModelProperty<Block> MODEL_MATERIAL = new ModelProperty<>();
    private static final String TAG = "material";

    private static final String UNIT = "unit";

    private Block material = RampMaterial.DEFAULT;
    /** The cells laid with this one; null for a piece set by command, which counts as part of a straight ramp. */
    @Nullable
    private RampUnit unit;

    public RampBlockEntity(BlockPos pos, BlockState state) {
        super(RampRegistry.RAMP_BE.get(), pos, state);
    }

    public Block material() {
        return material;
    }

    @Nullable
    public RampUnit unit() {
        return unit;
    }

    /** Set when the ramp is laid: what it is made of and which cells go with it. */
    public void place(Block stairs, RampUnit unit) {
        this.material = stairs;
        this.unit = unit;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The material of the ramp piece at {@code pos}, or the default if there is none. */
    public static Block materialAt(@Nullable net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof RampBlockEntity be ? be.material : RampMaterial.DEFAULT;
    }

    // --- save, sync, components ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(TAG, BuiltInRegistries.BLOCK.getKey(material).toString());
        if (unit != null) {
            BlockPos o = unit.origin().subtract(worldPosition);
            tag.putIntArray(UNIT, new int[] {o.getX(), o.getY(), o.getZ(), unit.uphill().get2DDataValue(),
                    unit.across().get2DDataValue(), unit.kind().ordinal()});
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Block read = tag.contains(TAG) ? BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse(tag.getString(TAG))) : null;
        material = read == null || read.defaultBlockState().isAir() ? RampMaterial.DEFAULT : read;
        int[] u = tag.getIntArray(UNIT);
        unit = u.length == 6 && u[5] >= 0 && u[5] < RampShapes.Kind.values().length
                ? new RampUnit(worldPosition.offset(u[0], u[1], u[2]), Direction.from2DDataValue(u[3]),
                        Direction.from2DDataValue(u[4]), RampShapes.Kind.values()[u[5]])
                : null;
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(MODEL_MATERIAL, material).build();
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Block stairs = input.get(RampRegistry.MATERIAL.get());
        if (stairs != null) material = stairs;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(RampRegistry.MATERIAL.get(), material);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(TAG);
    }
}
