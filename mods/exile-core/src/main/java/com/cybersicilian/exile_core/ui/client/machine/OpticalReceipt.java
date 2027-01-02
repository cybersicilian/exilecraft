package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** A payment has an absolute clock. A refresh of tank, charge, tuning or
 * control state cannot start that clock. Retry and new processing are distinct. */
final class OpticalReceipt {
    final ActivityState a;
    final CompoundTag q;
    final long start, paid;
    final int span;
    final double charge;

    OpticalReceipt(ActivityState state) {
        a=state;
        q=a.sample;
        start=q.contains("start",Tag.TAG_LONG)?q.getLong("start"):-1;
        span=q.getInt("transfer");
        paid=q.getLong("charge_used");
        charge=a.fill("charge","charge_limit");
    }

    boolean cell(String key,String point) {
        var cell=WorkRig.address(q,key);
        return cell!=null && PhysicalRoute.cell(cell).equals(a.route.at(point));
    }

    boolean targets(ActivityPulse e,String origin,String target) {
        return e!=null && e.start()==start && e.period()==span
                && e.from()!=null && e.from().equals(WorkRig.address(q,origin))
                && e.to()!=null && e.to().equals(WorkRig.address(q,target));
    }

    double progress(long now,float partial) {
        if (start<0 || now<start || span<=0 || span>100 || now-start>=span || !Float.isFinite(partial)) return -1;
        return min(1,((now-start)+unit(partial))/span);
    }

    boolean owns(ProcessWork.Job job,String destination) {
        return start>=0 && job.start()==start && job.period()>=span && job.destination().equals(destination);
    }

    double delivery(WorkshopFrame f) {
        return f.current && owns(f.job,"CHUTE") ? progress(f.tick,f.partial):-1;
    }

    static long units(List<Goods> list) {
        long n=0;
        for (var g:list) if (!g.empty()) n+=g.units();
        return n;
    }

    static long volume(ProcessWork.Job job) {
        long amount=0;
        for (var fluid:job.products()) if (!fluid.isEmpty()) amount+=fluid.getAmount();
        return amount;
    }

    /** Thin contactor and a scale on the local housing. No external beam
     * is inferred from this store, even when the last step spent energy. */
    void meter(WorkshopFrame f,Vec3 pad,boolean firing) {
        var edge=firing?BodyMesh.light(0xffffd986):f.m.edge;
        f.s.meter(pad,pad.add(0,5,0),charge,f.m.brace,edge,.64);
        double gap=firing?0:.5;
        f.m.box(f.m.shaft,pad.add(0,-1.28,0),.9,.4,.64);
        f.m.box(edge,pad.add(0,-.88+gap,0),.76,.4,.64);
    }
}
