package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.food.larder.CuringRack;
import com.cybersicilian.exile_core.part.client.Arrivals;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** A rack is addressed by a world offset, then by the hook on that chain.
 * Changes on earlier chains never shift the identity of the cut being drawn. */
public final class HookPose {
    private final ActivityState state;
    private final int[] air;
    private final Map<BlockPos,ActivityPulse[]> slots=new HashMap<>();
    private long now=Long.MIN_VALUE;
    private boolean quiet;

    HookPose(ActivityState state) {
        this.state=state;
        var measured=state.sample.getIntArray("draft");
        air=measured.length==1+state.sample.getInt("lofts") && measured.length<=5?measured:new int[0];
    }

    @Nullable public static HookPose read(FormedMasterBlockEntity be,long tick) {
        var a=ActivityState.of(be);
        if (a==null || a.hooks==null) return null;
        var h=a.hooks;
        if (h.now!=tick) h.sample(tick);
        return h;
    }

    private void sample(long tick) {
        now=tick;
        quiet=Minecraft.getInstance().options.screenEffectScale().get()<=.05;
        slots.clear();
        for (var e:state.events(tick)) {
            if (e.slot()<0 || e.slot()>=4 || e.item()==null || e.count()<=0) continue;
            var cell=switch(e.type()) {
                case "hook_in","hook_ready" -> e.to();
                case "hook_out" -> e.from();
                default -> null;
            };
            if (cell==null) continue;
            int x=cell.getX(),z=cell.getZ();
            for (int i=0;i<(state.turn&3);i++) { int tmp=x; x=-z; z=tmp; }
            var chain=new BlockPos(x,cell.getY(),z);
            var seen=slots.computeIfAbsent(chain,unused->new ActivityPulse[4]);
            if (seen[e.slot()]==null || e.serial()>seen[e.slot()].serial()) seen[e.slot()]=e;
        }
    }

    private static boolean current(CompoundTag data,long now) {
        long sampled=data.getLong("sampled");
        return data.contains("sampled",Tag.TAG_LONG) && sampled>=0 && sampled<=now && now-sampled<=1200;
    }

    private int floor(BlockPos chain) {
        return (chain.getY()+1)%3==0 ? (chain.getY()+1)/3 : -1;
    }

    public boolean present(BlockPos chain) {
        int floor=floor(chain);
        return floor>=0 && floor<=state.sample.getInt("lofts") && floor<=4;
    }

    public float air(BlockPos chain) {
        int floor=floor(chain);
        if (quiet || !current(state.sample,now) || floor<0 || floor>=air.length) return 0;
        return Math.clamp(air[floor],0,1000)*.001f;
    }

    public Arrivals.Seat at(BlockPos chain,CuringRack rack,int hook,float partial) {
        var item=rack.cut(hook);
        var angles=slots.get(chain);
        var e=angles!=null && hook<4?angles[hook]:null;
        if (quiet || e==null) return new Arrivals.Seat(item,0,1);
        double t=e.fraction(now,partial),move=during(t,.03,.82);
        if (item.isEmpty()) {
            // A removed loft, a reserve recovery, and a successful take
            // have different meanings. Only the take moves out on this hook.
            return e.type().equals("hook_out") && t<.82
                    ?new Arrivals.Seat(e.sample(),(float)(move*.35),(float)(1-move*move))
                    :new Arrivals.Seat(item,0,1);
        }
        if (!BuiltInRegistries.ITEM.getKey(item.getItem()).equals(e.item())) return new Arrivals.Seat(item,0,1);
        if (e.type().equals("hook_in"))
            return new Arrivals.Seat(item,(float)(.35*(1-move)),(float)(.71+.29*move));
        return new Arrivals.Seat(item,0,1);
    }

    public float tug(BlockPos chain,float partial) {
        var all=slots.get(chain);
        if (quiet || all==null) return 0;
        double pull=0;
        for (var e:all) if (e!=null && !e.type().equals("hook_ready")) {
            double t=e.fraction(now,partial);
            pull+=sin(t*TAU*1.5)*pow(1-t,2)*(e.type().equals("hook_in")?1:-1);
        }
        return (float)clamp(pull*5,-5,5);
    }

    CarrierPose cowl(long tick,float partial,boolean reduced) {
        if (reduced || !current(state.sample,tick) || air.length==0) return CarrierPose.PARKED;
        int exchange=0;
        for (int part:air) exchange+=clamp(part,0,1000);
        if (exchange==0) return CarrierPose.PARKED;
        // An integer ratio closes the turn before the clock wraps.
        long denominator=360000L*air.length;
        double angle=((floorMod(tick,denominator)*exchange)%denominator+partial*exchange)*360./denominator;
        return CarrierPose.turned(angle);
    }
}
