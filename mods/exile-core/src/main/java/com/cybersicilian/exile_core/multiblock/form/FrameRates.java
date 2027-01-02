package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.api.ExileServices;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Each paid grade has an independent budget per face. Native ports retain their own shared governor.
 * Per-resource windows survive same-tick reconfiguration and repeated capability lookup. */
final class FrameRates implements LivePorts.Limits {
    private final TransferWindow items=new TransferWindow(), energy=new TransferWindow(), fluid=new TransferWindow();
    private final FormedPartBlockEntity part;
    private final Direction face;
    private long pulse=Long.MIN_VALUE;

    FrameRates(FormedPartBlockEntity part,Direction face) { this.part=part; this.face=face; }
    private HatchPolicy policy=HatchPolicy.OPEN;
    HatchPolicy policy() { return policy; }
    private ItemStack sample=ItemStack.EMPTY;
    private java.util.function.Predicate<ItemStack> selector;
    boolean sample(ItemStack held) {
        if (held.isEmpty()) return false;
        var copy=held.copyWithCount(1);
        var level=part.getLevel();
        var test=level==null ? null : ExileServices.itemSelectors().compile(level,copy).orElse(null);
        if (level!=null && test==null) return false;
        sample=copy;
        selector=test;
        return true;
    }
    ItemStack sample() { return sample.copy(); }
    boolean policy(HatchPolicy next) {
        if (next.usesSample() && sample.isEmpty()) return false;
        if (!next.usesSample()) {
            sample=ItemStack.EMPTY;
            selector=null;
        }
        policy=next;
        return true;
    }
    boolean delivering;
    private long tick() { return part.getLevel().getGameTime(); }

    static int maximum(FrameSocket.Role role,PanelGrade grade) {
        return switch (role) {
            case INPUT, OUTPUT -> grade.items;
            case FLUID, DRAIN -> grade.millibuckets;
            case GENERATOR, RECEIVER, OPTICAL -> grade.fe;
            default -> 0;
        };
    }

    static String rating(FacadeItem module) {
        if (module.wooden() && module.role().rated()) return "  "+PhysicalUnits.ITEM_RATE.show(1.0/8,1);
        var grade=module.grade();
        return switch (module.role()) {
            case INPUT, OUTPUT -> "  "+PhysicalUnits.ITEM_RATE.show(grade.items);
            case FLUID, DRAIN -> "  "+PhysicalUnits.FLUID_RATE.show(grade.millibuckets);
            case GENERATOR, RECEIVER, OPTICAL -> "  "+EnergyUnits.watts(grade.fe);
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
        boolean out=role==FrameSocket.Role.OUTPUT || role==FrameSocket.Role.DRAIN || role==FrameSocket.Role.GENERATOR;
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

    private int allow(TransferWindow window,int rating) {
        if (window==items && items.cooling(tick(),8)) {
            var module=part.rack().module(face);
            if (module==null || module.wooden()) return 0;
        }
        return policy.enabled()?policy.take(window.remaining(tick(),policy.limit(rating),Integer.MAX_VALUE)):0;
    }
    private int max() {
        var module=part.rack().module(face);
        return module==null?0:maximum(module.role(),module.grade());
    }
    public boolean permits(ItemStack stack) {
        if (policy.usesSample() && selector==null && part.getLevel()!=null && !sample(sample))
            policy(HatchPolicy.CLOSED);
        return policy.accepts(stack,selector);
    }
    public boolean permits(FluidStack stack) { return policy.accepts(stack); }
    public boolean fills(FluidStack stack) {
        return part.rack().role(face)==FrameSocket.Role.FLUID && policy.accepts(stack);
    }
    public boolean filtersOutput() { return policy.filtered(); }

    /** The same tick window survives refits. Only a real beam may consume this allowance. */
    int optical() {
        return part.rack().role(face)==FrameSocket.Role.OPTICAL ? allow(energy,max()) : 0;
    }

    public boolean acceptsPower() { return policy.enabled() && part.rack().role(face)==FrameSocket.Role.RECEIVER; }
    public boolean suppliesPower() { return policy.enabled() && part.rack().role(face)==FrameSocket.Role.GENERATOR; }
    public int power(IEnergyStorage h) {
        int n=allow(energy,max());
        return policy.reserve()==0?n:Math.min(n,policy.free(h.getMaxEnergyStored()-h.getEnergyStored()));
    }
    public int discharge(IEnergyStorage h) {
        int n=allow(energy,max());
        return policy.reserve()==0?n:Math.min(n,policy.free(h.getEnergyStored()));
    }
    public void charged(int n) { commit(energy,n); }
    public void discharged(int n) { commit(energy,n); }

    public int fluid(IFluidHandler h) {
        if (part.rack().role(face)!=FrameSocket.Role.FLUID) return 0;
        int n=allow(fluid,max());
        if (policy.reserve()==0) return n;
        return h.getTanks()==1?Math.min(n,policy.free(h.getTankCapacity(0)-h.getFluidInTank(0).getAmount())):0;
    }
    public int outflow(IFluidHandler h) {
        if (part.rack().role(face)!=FrameSocket.Role.DRAIN) return 0;
        int n=allow(fluid,max());
        if (policy.reserve()==0) return n;
        return h.getTanks()==1?Math.min(n,policy.free(h.getFluidInTank(0).getAmount())):0;
    }
    public void drained(int n) { commit(fluid,n); }
    public void filled(int n) { commit(fluid,n); }

    public int insertion(IItemHandler h,int slot) {
        int n=allow(items,max());
        return policy.reserve()==0?n:Math.min(n,policy.free(h.getSlotLimit(slot)-h.getStackInSlot(slot).getCount()));
    }
    public int extraction(IItemHandler h,int slot) {
        int n=allow(items,max());
        return policy.reserve()==0?n:Math.min(n,policy.free(h.getStackInSlot(slot).getCount()));
    }
    public void inserted(IItemHandler h,int slot,int n) { commit(items,n); }
    public void extracted(int n) { commit(items,n); }
    @Override public void moved(FluidStack stack,int mb,boolean outgoing) {
        ProcessWork.transfer(part,face,stack,mb,outgoing,null);
    }
    @Override public void moved(ItemStack stack,int count,boolean outgoing) {
        ProcessWork.transfer(part,face,stack,count,outgoing,null);
    }
    @Override public void dispatched(IItemHandler from,ItemStack stack) {
        ProcessWork.transfer(part,face,stack,stack.getCount(),true,from);
    }
    @Override public void dispatched(IFluidHandler from,FluidStack stack,int mb) {
        ProcessWork.transfer(part,face,stack,mb,true,from);
    }
}
