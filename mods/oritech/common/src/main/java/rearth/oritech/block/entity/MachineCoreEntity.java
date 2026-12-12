package rearth.oritech.block.entity;

import org.jetbrains.annotations.Nullable;
import rearth.oritech.api.energy.EnergyApi;
import rearth.oritech.api.energy.containers.DelegatingEnergyStorage;
import rearth.oritech.api.energy.containers.SimpleEnergyStorage;
import rearth.oritech.api.fluid.FluidApi;
import rearth.oritech.api.item.ItemApi;
import rearth.oritech.OritechPlatform;
import rearth.oritech.block.base.entity.MachineBlockEntity;
import rearth.oritech.block.blocks.processing.MachineCoreBlock;
import rearth.oritech.init.BlockEntitiesContent;
import rearth.oritech.util.MultiblockMachineController;
import rearth.oritech.util.PortRole;
import rearth.oritech.util.RelativePosition;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class MachineCoreEntity extends BlockEntity implements ItemApi.BlockProvider, EnergyApi.BlockProvider, FluidApi.BlockProvider {
    
    private BlockPos controllerOffset = BlockPos.ZERO;
    private MultiblockMachineController controllerEntity;
    private final Map<Direction, DelegatingEnergyStorage> delegatedEnergy = new HashMap<>(6);
    private final Map<Direction, FluidApi.FluidStorage> delegatedFluid = new HashMap<>(6);
    private final Map<Direction, ItemApi.InventoryStorage> delegatedItem = new HashMap<>(6);
    private PortRole role = PortRole.NONE;
    
    public MachineCoreEntity(BlockPos pos, BlockState state) {
        super(BlockEntitiesContent.MACHINE_CORE_ENTITY, pos, state);
    }
    
    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registryLookup) {
        super.saveAdditional(nbt, registryLookup);
        nbt.putInt("controller_x", controllerOffset.getX());
        nbt.putInt("controller_y", controllerOffset.getY());
        nbt.putInt("controller_z", controllerOffset.getZ());
        if (role != PortRole.NONE) nbt.putString("port_role", role.id());
    }
    
    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registryLookup) {
        super.loadAdditional(nbt, registryLookup);
        var storedPosition = new BlockPos(nbt.getInt("controller_x"), nbt.getInt("controller_y"), nbt.getInt("controller_z"));
        controllerOffset = RelativePosition.normalizeOffset(storedPosition, worldPosition);
        role = PortRole.of(nbt.getString("port_role"));
    }

    /** Pack change (#449): this core's port role; a plain core passes nothing. */
    public PortRole getPortRole() {
        return role;
    }

    /** Sets the port role, and tells neighbours (pipes, belts, wires) that what this block offers has changed. */
    public void setPortRole(PortRole role) {
        if (this.role == role) return;
        this.role = role;
        resetCaches();
        setChanged();
        if (level != null && getBlockState().hasProperty(MachineCoreBlock.PORT))   // the mark on the model (#2971)
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(MachineCoreBlock.PORT, role));
        if (level instanceof ServerLevel server) {
            OritechPlatform.INSTANCE.resetCapabilities(server, worldPosition);
            server.blockUpdated(worldPosition, getBlockState().getBlock());
        }
    }

    /** Could the machine this core belongs to use the stack (an item-in port takes nothing else)? */
    private boolean controllerAccepts(ItemStack stack) {
        return !(getCachedController() instanceof MachineBlockEntity machine) || machine.acceptsInput(stack);
    }
    
    public BlockPos getControllerPos() {
        return worldPosition.offset(controllerOffset);
    }
    
    public void setControllerPos(BlockPos controllerPos) {
        var newOffset = RelativePosition.toOffset(controllerPos, worldPosition);
        if (controllerOffset.equals(newOffset)) return;

        this.controllerOffset = newOffset;
        this.controllerEntity = null;    // forces cache reload
        this.setChanged();
    }
    
    @Nullable
    public MultiblockMachineController getCachedController() {
        if (level == null || !this.getBlockState().getValue(MachineCoreBlock.USED)) return null;
        
        if (controllerEntity == null || ((BlockEntity) controllerEntity).isRemoved()) {
            var candidate = Objects.requireNonNull(level).getBlockEntity(getControllerPos());
            if (candidate instanceof MultiblockMachineController controller) {
                controllerEntity = controller;
            } else {
                controllerEntity = null;
            }
        }
        
        return controllerEntity;
    }
    
    @Nullable
    private EnergyApi.EnergyStorage getMainEnergyStorage(Direction direction) {
        
        var isUsed = this.getBlockState().getValue(MachineCoreBlock.USED);
        if (!isUsed) return null;
        
        var controllerEntity = getCachedController();
        if (controllerEntity == null) return new SimpleEnergyStorage(0, 0, 0);    // this should never happen
        return controllerEntity.getEnergyStorageForMultiblock(direction);
    }
    
    private FluidApi.FluidStorage getMainFluidStorage(Direction direction) {
        
        var isUsed = this.getBlockState().getValue(MachineCoreBlock.USED);
        if (!isUsed) return null;
        
        var controllerEntity = getCachedController();
        if (!(controllerEntity instanceof FluidApi.BlockProvider fluidProvider)) return null;
        return fluidProvider.getFluidStorage(direction);
    }
    
    private ItemApi.InventoryStorage getMainItemStorage(Direction direction) {
        
        var isUsed = this.getBlockState().getValue(MachineCoreBlock.USED);
        if (!isUsed) return null;
        
        var controllerEntity = getCachedController();
        if (!(controllerEntity instanceof ItemApi.BlockProvider itemProvider)) return null;
        return itemProvider.getInventoryStorage(direction);
    }
    
    @Nullable
    private EnergyApi.EnergyStorage getEnergyStorageDelegated(Direction direction) {
        if (role != PortRole.POWER) return null;
        return delegatedEnergy.computeIfAbsent(direction, dir -> {
            if (getMainEnergyStorage(dir) == null) return null;
            return new DelegatingEnergyStorage(() -> getMainEnergyStorage(dir), this::isEnabled);
        });
    }
    
    private FluidApi.FluidStorage getFluidStorageDelegated(Direction direction) {
        if (!role.fluids()) return null;
        return delegatedFluid.computeIfAbsent(direction, dir -> {
            if (getMainFluidStorage(dir) == null) return null;
            return PortStorages.fluids(() -> getMainFluidStorage(dir), this::isEnabled, role.takesIn());
        });
    }
    
    private ItemApi.InventoryStorage getItemStorageDelegated(Direction direction) {
        if (!role.items()) return null;
        return delegatedItem.computeIfAbsent(direction, dir -> {
            if (getMainItemStorage(dir) == null) return null;
            return PortStorages.items(() -> getMainItemStorage(dir), this::isEnabled, role.takesIn(), this::controllerAccepts);
        });
    }
    
    public void resetCaches() {
        delegatedItem.clear();
        delegatedFluid.clear();
        delegatedEnergy.clear();
    }
    
    public boolean isEnabled() {
        return this.getBlockState().getValue(MachineCoreBlock.USED);
    }
    
    @Override
    public EnergyApi.EnergyStorage getEnergyStorage(Direction direction) {
        return getEnergyStorageDelegated(direction);
    }
    
    @Override
    public ItemApi.InventoryStorage getInventoryStorage(Direction direction) {
        return getItemStorageDelegated(direction);
    }
    
    @Override
    public FluidApi.FluidStorage getFluidStorage(Direction direction) {
        return getFluidStorageDelegated(direction);
    }
}
