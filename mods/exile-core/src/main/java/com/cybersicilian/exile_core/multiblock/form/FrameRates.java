package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Each face has its own grade and transfer budget. Native ports retain their own shared governor.
 * Per-resource windows survive same-tick reconfiguration and repeated capability lookup. */
final class FrameRates implements LivePorts.Limits {
    private final TransferWindow items=new TransferWindow(), energy=new TransferWindow(), fluid=new TransferWindow();
    private final FormedPartBlockEntity part;
    private final Direction face;
    private long pulse=Long.MIN_VALUE;

    FrameRates(FormedPartBlockEntity part,Direction face) { this.part=part; this.face=face; }
    private long tick() { return part.getLevel().getGameTime(); }
    static String rating(FacadeItem module) {
        var grade=module.grade();
        return switch (module.role()) {
            case INPUT, OUTPUT -> "  "+PhysicalUnits.ITEM_RATE.show(grade.items);
            case FLUID -> "  "+PhysicalUnits.FLUID_RATE.show(grade.millibuckets);
            case GENERATOR, RECEIVER -> "  "+EnergyUnits.watts(grade.fe);
            default -> "";
        };
    }

    private void commit(TransferWindow window,int n) {
        long now=tick();
        if (n<=0) return;
        window.commit(now,n);
        part.setChanged();
        if (now<pulse || !(part.getLevel() instanceof ServerLevel level)) return;
        pulse=now+8;
        var at=part.getBlockPos();
        level.blockEvent(at,part.getBlockState().getBlock(),FaceRack.MOVE,face.get3DDataValue());
        var role=part.rack().role(face);
        boolean out=role==FrameSocket.Role.OUTPUT || role==FrameSocket.Role.GENERATOR;
        double gap=out?.53:.8, step=out?.04:-.04;
        level.sendParticles(window==energy ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.END_ROD,
                at.getX()+.5+gap*face.getStepX(),at.getY()+.5,at.getZ()+.5+gap*face.getStepZ(),
                0,step*face.getStepX(),0,step*face.getStepZ(),1);
    }

    void save(net.minecraft.nbt.CompoundTag tag) {
        if (items.snapshot().length!=0) tag.putLongArray("items",items.snapshot());
        if (energy.snapshot().length!=0) tag.putLongArray("energy",energy.snapshot());
        if (fluid.snapshot().length!=0) tag.putLongArray("fluid",fluid.snapshot());
    }
    void restore(net.minecraft.nbt.CompoundTag tag) {
        items.restore(tag.getLongArray("items"));
        energy.restore(tag.getLongArray("energy"));
        fluid.restore(tag.getLongArray("fluid"));
    }

    public boolean acceptsPower() { return part.rack().role(face)==FrameSocket.Role.RECEIVER; }
    public boolean suppliesPower() { return part.rack().role(face)==FrameSocket.Role.GENERATOR; }
    public int outflow(IFluidHandler h) { return fluid(h); }
    public void drained(int n) { commit(fluid,n); }
    public int insertion(IItemHandler h,int slot) { return extraction(); }
    public int extraction() {
        var module=part.rack().module(face);
        return module==null ? 0 : items.remaining(tick(),module.grade().items,Integer.MAX_VALUE);
    }
    public void inserted(IItemHandler h,int slot,int n) { commit(items,n); }
    public void extracted(int n) { commit(items,n); }
    public int power(IEnergyStorage h) { return discharge(); }
    public int discharge() {
        var module=part.rack().module(face);
        return module==null ? 0 : energy.remaining(tick(),module.grade().fe,Integer.MAX_VALUE);
    }
    public void charged(int n) { commit(energy,n); }
    public void discharged(int n) { commit(energy,n); }
    public int fluid(IFluidHandler h) {
        var module=part.rack().module(face);
        return module==null ? 0 : fluid.remaining(tick(),module.grade().millibuckets,Integer.MAX_VALUE);
    }
    public void filled(int n) { commit(fluid,n); }
}
