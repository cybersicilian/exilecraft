package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A harvesting pass may visit several physical cells in one tick. Record each
 * successful leg at its actual cell. Quantities are never replayed into storage.
 * A refused move, probe or failed replant leaves no visible transfer.
 */
public final class WorkPass {
    private final FormedMachine machine;
    private final ProcessWork.Operation work=new ProcessWork.Operation();
    private static final int MAX_LEGS=96;
    private final List<Leg> travel=new ArrayList<>();

    public WorkPass(FormedMachine machine) { this.machine=machine; }

    /** Offset in the drawing's own coordinate system. */
    public record Leg(BlockPos offset,boolean outward,ProcessWork.Goods cargo) {}

    // Index the job's existing samples. A wide plot can visit many identical
    // crops, but their item components only need to cross the network once.
    static List<Leg> read(CompoundTag job,List<ProcessWork.Goods> inputs,List<ProcessWork.Goods> outputs) {
        var data=job.getIntArray("legs");
        if (data.length==0 || data.length%3!=0 || data.length>3*MAX_LEGS) return List.of();
        var result=new ArrayList<Leg>();
        int[] sent=job.getIntArray("shipped").clone();
        int[] seenIn=new int[inputs.size()], seenOut=new int[outputs.size()];
        for (int i=0;i<data.length;i+=3) {
            int packed=data[i], index=data[i+1], units=data[i+2];
            var offset=new BlockPos((byte)packed,(byte)(packed>>>8),(byte)(packed>>>16));
            var group=index<0?inputs:outputs;
            int slot=index<0?~index:index;
            if (slot>=group.size() || offset.distManhattan(BlockPos.ZERO)>96) continue;
            var sample=group.get(slot);
            if (units<=0 || units>sample.units()) continue;
            int[] seen=index<0?seenIn:seenOut;
            if (units>sample.units()-seen[slot]) continue;
            seen[slot]+=units;
            // A loaded leg already sent through an outlet must not also
            // arrive on the rail. Allocate dispatches in collection order.
            if (index>=0 && slot<sent.length) {
                int debit=Math.clamp(sent[slot],0,units);
                sent[slot]-=debit;
                units-=debit;
            }
            if (units>0) result.add(new Leg(offset,index>=0,new ProcessWork.Goods(sample.sample(),units)));
        }
        return List.copyOf(result);
    }

    public void leg(BlockPos point, boolean outward, ItemStack cargo, int units) {
        if (cargo.isEmpty() || units<=0) return;
        (outward?work.output():work.input()).add(cargo,units);
        if (travel.size()>=MAX_LEGS) return;
        var offset=point.subtract(machine.controllerPos());
        if (offset.distManhattan(BlockPos.ZERO)>96) return;
        for (int i=0;i<machine.rotation();i++) offset=new BlockPos(offset.getZ(),offset.getY(),-offset.getX());
        travel.add(new Leg(offset,outward,new ProcessWork.Goods(cargo.copyWithCount(1),units)));
    }

    public void finish(int duration) {
        if (machine.level().isClientSide() || work.input().empty() && work.output().empty()) return;
        ProcessWork.commit(machine,duration,work.input(),work.output(),ProcessWork.Destination.CHUTE);
        if (travel.isEmpty()) return;
        var job=ProcessWork.Job.read(machine.data(),machine.level().registryAccess());
        int[] packed=new int[3*travel.size()];
        int count=0;
        for (var leg:travel) {
            var group=leg.outward()?job.outputs():job.inputs();
            for (int i=0;i<group.size();i++) if (group.get(i).matches(leg.cargo().sample())) {
                var p=leg.offset();
                packed[count++]=(p.getX()&255) | (p.getY()&255)<<8 | (p.getZ()&255)<<16;
                packed[count++]=leg.outward()?i:~i;
                packed[count++]=leg.cargo().units();
                break;
            }
        }
        machine.data().getCompound(ProcessWork.JOB).putIntArray("legs",java.util.Arrays.copyOf(packed,count));
    }

    /** Each observer belongs to one harvest or sowing attempt. */
    public final class Tray implements IItemHandler {
        private BlockPos at;
        private final IItemHandler bin;
        private final ProcessWork.Batch in=new ProcessWork.Batch(), out=new ProcessWork.Batch();

        public Tray(BlockPos at,IItemHandler bin) { this.at=at.immutable(); this.bin=bin; }
        public void from(BlockPos actual) { at=actual.immutable(); }
        @Override public int getSlots() { return bin.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return bin.getStackInSlot(slot); }
        @Override public int getSlotLimit(int slot) { return bin.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot,ItemStack s) { return bin.isItemValid(slot,s); }
        @Override public ItemStack insertItem(int slot,ItemStack s,boolean simulate) {
            var rest=bin.insertItem(slot,s,simulate);
            if (!simulate) out.add(s,s.getCount()-rest.getCount());
            return rest;
        }
        @Override public ItemStack extractItem(int slot,int amount,boolean simulate) {
            var taken=bin.extractItem(slot,amount,simulate);
            if (!simulate) in.add(taken);
            return taken;
        }

        public void accept() {
            for (var paid:in.view()) leg(at,false,paid.sample(),paid.units());
            for (var goods:out.view()) leg(at,true,goods.sample(),goods.units());
        }
    }
}
