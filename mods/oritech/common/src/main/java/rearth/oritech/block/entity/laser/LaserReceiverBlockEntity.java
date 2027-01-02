package rearth.oritech.block.entity.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.api.energy.EnergyApi;
import rearth.oritech.api.energy.containers.DelegatingEnergyStorage;
import rearth.oritech.api.energy.containers.SimpleEnergyStorage;
import rearth.oritech.api.laser.BeamEnergy;
import rearth.oritech.api.networking.NetworkedBlockEntity;
import rearth.oritech.init.BlockEntitiesContent;
import rearth.oritech.init.OritechConfig;

/**
 * Laser Receiver (pack change 13, #1104), the step-down from beam to wire. Only a beam fills it: the laser asks for
 * the side-less store ({@code getEnergyStorage(null)}), which keeps {@code receiverPercent} of what arrives. Every real
 * side only gives energy out, and the receiver pushes into whatever store sits next to it, so wires on any side carry
 * the energy off. Nothing put into a side gets in, so a wire can never feed a beam back.
 */
public class LaserReceiverBlockEntity extends NetworkedBlockEntity implements EnergyApi.BlockProvider {
    
    /** Most energy the receiver pushes to one neighbour in a tick. */
    private static final long PUSH_PER_TICK = 8_192;
    
    private final SimpleEnergyStorage stored;
    private final EnergyApi.EnergyStorage beamSide;
    private final EnergyApi.EnergyStorage wireSide;
    
    public LaserReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntitiesContent.LASER_RECEIVER_ENTITY, pos, state);
        var capacity = OritechConfig.laserArmConfig.receiverCapacity.get();
        stored = new SimpleEnergyStorage(capacity, capacity, capacity, this::setChanged);
        beamSide = new DelegatingEnergyStorage(stored, null) {
            @Override public boolean supportsExtraction() { return false; }
            @Override public long extract(long amount, boolean simulate) { return 0; }
            
            @Override
            public long insert(long amount, boolean simulate) {
                var kept = received(amount);
                if (kept <= 0) return 0;
                var taken = stored.insert(kept, simulate);
                // report the beam energy that bought what was kept, so the laser pays for the loss too
                return taken >= kept ? amount : BeamEnergy.inputFor(taken, percent());
            }
        };
        wireSide = new DelegatingEnergyStorage(stored, null) {
            @Override public boolean supportsInsertion() { return false; }
            @Override public long insert(long amount, boolean simulate) { return 0; }
        };
    }
    
    private static int percent() {
        return OritechConfig.laserArmConfig.receiverPercent.get();
    }
    
    /** Energy kept from {@code beam} energy of beam: rounds down, so the loss is never zero (exile-rules LaserPower). */
    public static long received(long beam) {
        return BeamEnergy.output(beam, percent());
    }
    
    @Override
    public EnergyApi.EnergyStorage getEnergyStorage(@Nullable Direction direction) {
        return direction == null ? beamSide : wireSide;
    }
    
    @Override
    public void serverTick(Level world, BlockPos pos, BlockState state, NetworkedBlockEntity blockEntity) {
        long last = world.getGameTime() - 1;
        boolean signal = arrived == last || previous == last;
        var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
        if (state.getValue(lit) != signal)
            world.setBlock(pos, state.setValue(lit, signal), net.minecraft.world.level.block.Block.UPDATE_ALL);
        if (stored.getAmount() <= 0) return;
        for (var side : Direction.values()) {
            var neighbour = EnergyApi.BLOCK.find(world, pos.relative(side), side.getOpposite());
            if (neighbour == null || !neighbour.supportsInsertion()) continue;
            EnergyApi.transfer(stored, neighbour, PUSH_PER_TICK, false);
            if (stored.getAmount() <= 0) return;
        }
    }
    
    private long arrived = Long.MIN_VALUE;
    private long previous = Long.MIN_VALUE;

    /** Sample the completed tick, independent of the emitter and receiver ticker order. */
    public void arrive(long tick) {
        if (tick != arrived) {
            previous = arrived;
            arrived = tick;
        }
    }

    public long getStored() {
        return stored.getAmount();
    }
    
    @Override
    protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registryLookup) {
        super.saveAdditional(nbt, registryLookup);
        nbt.putLong("energy", stored.getAmount());
    }
    
    @Override
    protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registryLookup) {
        super.loadAdditional(nbt, registryLookup);
        stored.setAmount(nbt.getLong("energy"));
    }
}
