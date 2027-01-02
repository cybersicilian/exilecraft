package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Curing;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** Hooks have stable indices on a chain. A saved rack has no active physical hooks. */
final class HookFlow {
    private HookFlow() {}

    static int occupied(CuringRack rack) {
        int mask=0;
        for (int i=0;i<rack.size();i++) if (!rack.cut(i).isEmpty()) mask |= 1<<i;
        return mask;
    }

    static int ready(CuringRack rack) {
        int mask=0;
        for (int i=0;i<rack.size();i++)
            if (!rack.cut(i).isEmpty() && rack.cure(i)>=1) mask |= 1<<i;
        return mask;
    }

    static void hung(FormedMachine m,BlockPos chain,CuringRack rack,int before) {
        events(m,chain,rack,occupied(rack)&~before,"hook_in");
    }

    static void ripened(FormedMachine m,BlockPos chain,CuringRack rack,int before) {
        events(m,chain,rack,ready(rack)&~before,"hook_ready");
    }

    private static void events(FormedMachine m,BlockPos chain,CuringRack rack,int mask,String event) {
        for (;mask!=0;mask&=mask-1) {
            int i=Integer.numberOfTrailingZeros(mask);
            var cut=rack.cut(i);
            MachineActivity.emit(m,event,16,null,chain,cut,cut.getCount(),i,Math.round(1000*rack.cure(i)));
        }
    }

    static void taken(FormedMachine m,BlockPos chain,CuringRack rack,int before,ItemStack cut) {
        int removed=before&~occupied(rack);
        if (cut.isEmpty() || removed==0) return;
        int slot=Integer.bitCount(removed)==1 ? Integer.numberOfTrailingZeros(removed) : -1;
        MachineActivity.emit(m,"hook_out",16,chain,null,cut,cut.getCount(),slot,0);
    }

    static void recovered(FormedMachine m,BlockPos chain,ItemStack cut) {
        if (!cut.isEmpty()) MachineActivity.emit(m,"hook_recover",16,chain,null,cut,cut.getCount(),-1,0);
    }
    /** Motion follows measured outdoor exchange only, never an inferred fan or the
     * mere presence of a cowl. Aging and cure stay in the original per-hook records. */
    static void climate(FormedMachine m,boolean complete) {
        if (!complete) {
            if (!MachineActivity.state(m.data()).isEmpty()
                    && MachineActivity.sample(m,new net.minecraft.nbt.CompoundTag())) m.changed();
            return;
        }
        long now=m.level().getGameTime();
        int lofts=com.cybersicilian.exile_core.multiblock.form.Bays.count(m);
        var old=MachineActivity.state(m.data());
        if ("curing".equals(old.getString("kind")) && lofts==old.getInt("lofts")
                && now>=old.getLong("sampled") && now-old.getLong("sampled")<RoomClimates.REFRESH_TICKS) return;
        var sample=new net.minecraft.nbt.CompoundTag();
        sample.putString("kind","curing");
        sample.putInt("lofts",lofts);
        sample.putLong("sampled",now);
        sample.putDouble("rate",ServiceWork.rate(m));
        var base=m.layout().cellsOf(CuringChamber.HOOKS).stream().findFirst()
                .map(m::worldPos).orElse(m.controllerPos()).below();
        var draft=new int[lofts+1];
        int cool=0;
        for (int i=0;i<=lofts;i++) {
            var point=i==0 ? base : m.controllerPos().above(3*i-2);
            var room=RoomClimates.effectsAt(m.level(),point);
            var air=room.ventilation();
            if (room.enclosed() && air.outsideFaces()>0)
                draft[i]=(int)Math.round(1000*Math.clamp(air.outdoor(),0,1));
            var reading=RoomClimate.read(room,RoomClimates.outdoor(m.level(),point),RoomClimate.AVERAGE_SUN);
            if (Curing.cool(reading.storage())) cool|=1<<i;
        }
        sample.putIntArray("draft",draft);
        sample.putInt("cool",cool);
        if (MachineActivity.sample(m,sample)) m.changed();
    }
}
