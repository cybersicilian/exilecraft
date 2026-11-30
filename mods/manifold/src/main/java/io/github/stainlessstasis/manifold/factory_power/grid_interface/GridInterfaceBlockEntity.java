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
import org.jetbrains.annotations.Nullable;

/**
 * Where a Manifold power network meets the pack's FE network (#35, #1141). FE pushed in through
 * {@code Capabilities.EnergyStorage.BLOCK} is what the network draws when its own supply falls short; a surplus
 * fills the store for FE neighbours to pull out; both at 2,000 W per FE/t. The store belongs to the factory network
 * (#1144, {@code adapter.ForeignLines}), so it stays on the grid while the chunk is unloaded, saved with the network,
 * and an adapted FE line keeps drawing from it or filling it at its measured rate.
 */
public class GridInterfaceBlockEntity extends BlockEntity implements PowerLinkable, CableAnchorProvider {
    /** One second at the full rate, so a 20-tick step can still draw a whole second's worth. */
    public static final double CAPACITY_FE = 20_000;
    /** 2 MW each way. */
    public static final double MAX_FE_PER_TICK = 1_000;

    private @Nullable GridEnergyBuffer buffer;
    /** A pre-adapter save kept the store here; it seeds the network's store once. */
    private double legacyStoredFe;
    private double lastSavedFe;

    public GridInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(ManifoldBlockEntities.GRID_INTERFACE.get(), pos, state);
    }

    /** The FE store; null on the client and before load. */
    public @Nullable GridEnergyBuffer getEnergy() {
        return buffer;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;
        GlobalPos pos = globalPos(serverLevel);
        FactoryNetwork network = FactoryNetwork.get(serverLevel);
        buffer = network.getAdapters().energyBuffer(pos, legacyStoredFe, serverLevel::getGameTime);
        lastSavedFe = buffer.storedFe();
        PowerGrid grid = network.getPowerGrid();
        grid.registerStorage(pos, buffer);
        grid.setMaxConnections(pos, getMaxPowerConnections());
    }

    /** The grid moves energy without telling anyone, so the network is marked for saving when the store changed. */
    void serverTick() {
        if (buffer != null && buffer.storedFe() != lastSavedFe && level instanceof ServerLevel serverLevel) {
            lastSavedFe = buffer.storedFe();
            FactoryNetwork.get(serverLevel).markForSave();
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
    protected void loadAdditional(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        super.loadAdditional(tag, registries);
        legacyStoredFe = tag.getDouble("StoredFe");
    }
}
