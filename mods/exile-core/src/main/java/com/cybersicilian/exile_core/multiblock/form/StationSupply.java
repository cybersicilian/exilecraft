package com.cybersicilian.exile_core.multiblock.form;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Stored on a fitted frame. These inputs are for the service equipment only.
 * No connection to a reactor, particle inventory, room controller or machine bus.
 * LivePorts wraps each entry with the mounting revision and normal face budgets.
 */
final class StationSupply implements IEnergyStorage,IFluidHandler {
    private static final int ENERGY=16000,WATER=4000;
    private final FormedPartBlockEntity part;
    private int charge,water;
    int zone;
    int sample=-1;
    private Direction sampledFace;
    private long sampledRevision;
    private NativeAccess.Target sampledOwner;

    // Sample identity is transient. Never attribute a former controller's result to its successor.
    boolean currentSample() {
        if (sample<0 || sampledOwner==null) return false;
        var live=NativeAccess.link(part,sampledFace);
        boolean current=sampledOwner.matches(live) && live.role()==FrameSocket.Role.PANEL
                && sampledRevision==live.revision();
        // Once a disconnect is observed, repairs require a fresh paid reading.
        // Wall probes also depend on their enclosure, which has no controller identity.
        if (current && StationPanel.GROW.equals(live.design().drawing().block())) {
            current=IrrigationStation.valid(live.level(),live.root(),ServicePosts.outward(live.design()));
        }
        if (!current) {
            sample=-1;
            sampledOwner=null;
            sampledFace=null;
        }
        return current;
    }

    int pressure;
    long pressureTick;
    long lastUse;
    int lastPower;
    StationSupply(FormedPartBlockEntity part) { this.part=part; }

    static StationSupply find(ServerLevel level,BlockPos root,NativeFrames.Layout layout,FrameSocket.Role role) {
        return find(level,root,layout,role,s->true);
    }
    static StationSupply find(ServerLevel level,BlockPos root,NativeFrames.Layout layout,
                              FrameSocket.Role role,Predicate<StationSupply> enough) {
        for (var offset:layout.sockets()) {
            var at=root.offset(offset);
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity p)
                    || !p.fitted() || p.isRemoved() || !root.equals(p.masterPos()) || !layout.key().equals(p.nativeDesign()))
                continue;
            for (Direction side:p.rack().faces()) {
                if (p.rack().role(side)==role && layout.allows(offset,side,role)
                        && enough.test(p.supply)) return p.supply;
            }
        }
        return null;
    }

    void recover(ServerLevel level,boolean energy,boolean fluid) {
        String family=part.stationFamily();
        if (family.isBlank()) return;
        int paid=energy?charge:0;
        FluidStack contents=fluid?getFluidInTank(0):FluidStack.EMPTY;
        if (paid==0 && contents.isEmpty()) return;
        debit(paid,contents.getAmount());
        if (paid>0) ServiceReserve.release(level,part.getBlockPos(),family,paid,FluidStack.EMPTY);
        if (!contents.isEmpty()) ServiceReserve.release(level,part.getBlockPos(),family,0,contents);
    }

    void save(CompoundTag tag) {
        if (charge>0) tag.putInt("service_charge",charge);
        if (water>0) tag.putInt("service_water",water);
        if (zone!=0) tag.putInt("service_zone",zone);
        if (lastPower>0) {
            tag.putInt("service_load",lastPower);
            tag.putLong("service_sample",lastUse);
        }
    }
    void load(CompoundTag tag) {
        sample=-1;
        sampledOwner=null;
        pressure=0;
        pressureTick=0;
        charge=Math.clamp(tag.getInt("service_charge"),0,ENERGY);
        water=Math.clamp(tag.getInt("service_water"),0,WATER);
        zone=Math.clamp(tag.getInt("service_zone"),0,3);
        lastPower=Math.clamp(tag.getInt("service_load"),0,ENERGY);
        lastUse=tag.getLong("service_sample");
    }
    int water() { return water; }
    void refill(int n) {
        water=Math.clamp((long)water+n,0,WATER);
        part.setChanged();
    }
    int cycle() {
        zone=(zone+1)%4;
        part.setChanged();
        return zone;
    }
    void debit(int energy,int fluid) {
        if (energy<0 || fluid<0 || energy>charge || fluid>water) throw new IllegalStateException("Service budget changed");
        charge-=energy;
        water-=fluid;
        part.setChanged();
    }
    void record(NativeAccess access,int energy,long now,int value) {
        sampledFace=access.face();
        sampledRevision=access.revision();
        sampledOwner=access.target();
        sample=value;
        lastPower=energy;
        lastUse=now;
        part.setChanged();
    }
    public int getEnergyStored() { return charge; }
    public int getMaxEnergyStored() { return ENERGY; }
    public boolean canReceive() { return true; }
    public boolean canExtract() { return false; }
    public int extractEnergy(int n,boolean simulate) { return 0; }
    public int receiveEnergy(int n,boolean simulate) {
        int accepted=Math.clamp(n,0,ENERGY-charge);
        if (!simulate && accepted>0) {
            charge+=accepted;
            part.setChanged();
        }
        return accepted;
    }
    public int getTanks() { return 1; }
    public int getTankCapacity(int i) { return i==0?WATER:0; }
    public FluidStack getFluidInTank(int i) {
        return i==0 && water>0 ? new FluidStack(Fluids.WATER,water) : FluidStack.EMPTY;
    }
    public boolean isFluidValid(int i,FluidStack stack) {
        return i==0 && !stack.isEmpty() && FluidStack.isSameFluidSameComponents(stack,new FluidStack(Fluids.WATER,1));
    }
    public int fill(FluidStack stack,FluidAction action) {
        if (!isFluidValid(0,stack)) return 0;
        int n=Math.clamp(stack.getAmount(),0,WATER-water);
        if (action.execute() && n>0) {
            water+=n;
            part.setChanged();
        }
        return n;
    }
    public FluidStack drain(FluidStack requested,FluidAction action) { return FluidStack.EMPTY; }
    public FluidStack drain(int n,FluidAction action) { return FluidStack.EMPTY; }
}
