package io.github.stainlessstasis.manifold.factory_power.grid_interface;

import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_power.CableAnchorProvider;
import io.github.stainlessstasis.manifold.factory_power.GridEnergyBuffer;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.factory_power.network.PowerLinkable;
import io.github.stainlessstasis.manifold.registry.ManifoldBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Where a Manifold power network meets the pack's FE network (#35, #1141). FE pushed in through
 * {@code Capabilities.EnergyStorage.BLOCK} is what the network draws when its own supply falls short; a surplus
 * fills the store for FE neighbours to pull out; both at 2,000 W per FE/t. Live only: the store joins the grid on
 * load and leaves on unload, as the FE side only runs while loaded.
 */
public class GridInterfaceBlockEntity extends BlockEntity implements PowerLinkable, CableAnchorProvider {
    /** One second at the full rate, so a 20-tick step can still draw a whole second's worth. */
    public static final double CAPACITY_FE = 20_000;
    /** 2 MW each way. */
    public static final double MAX_FE_PER_TICK = 1_000;

    private final GridEnergyBuffer buffer = new GridEnergyBuffer(CAPACITY_FE, MAX_FE_PER_TICK);
    private double lastSavedFe;

    public GridInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(ManifoldBlockEntities.GRID_INTERFACE.get(), pos, state);
    }

    public GridEnergyBuffer getEnergy() {
        return buffer;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;
        GlobalPos pos = globalPos(serverLevel);
        PowerGrid grid = FactoryNetwork.get(serverLevel).getPowerGrid();
        grid.registerStorage(pos, buffer);
        grid.setMaxConnections(pos, getMaxPowerConnections());
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        leaveGrid();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        leaveGrid();
    }

    private void leaveGrid() {
        if (level instanceof ServerLevel serverLevel) {
            FactoryNetwork.get(serverLevel).getPowerGrid().unregisterStorage(globalPos(serverLevel));
        }
    }

    /** The grid moves energy without telling the block entity, so the store is marked for saving when it changed. */
    void serverTick() {
        if (buffer.storedFe() != lastSavedFe) {
            lastSavedFe = buffer.storedFe();
            setChanged();
        }
    }

    private GlobalPos globalPos(ServerLevel serverLevel) {
        return GlobalPos.of(serverLevel.dimension(), getBlockPos());
    }

    @Override
    public Vec3 getCableAnchorPos() {
        return Vec3.atCenterOf(getBlockPos());
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("StoredFe", buffer.storedFe());
    }

    @Override
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        buffer.setStoredFe(tag.getDouble("StoredFe"));
        lastSavedFe = buffer.storedFe();
    }
}
