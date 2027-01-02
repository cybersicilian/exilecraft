package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The gene reader keeps its sample. Only the first growth step spends a
 * barrel charge. The native world owns the animal and the kept door. */
final class Incubator implements WorkRig {
    private final OpticalReceipt clock;
    private final Goods sample;
    private final int steps,grown,portions;
    private final boolean chamber, hatch, valid;
    private final PassCargo.Rack tray=new PassCargo.Rack(9);

    Incubator(ActivityState state,Job job) {
        clock=new OpticalReceipt(state);
        var q=state.sample;
        sample=clock.cell("reader","reader")?PassCargo.goods(q.getString("sample"),1):Goods.EMPTY;
        steps=q.getInt("steps");
        grown=q.getInt("grown");
        chamber=new BlockPos(0,-2,0).equals(WorkRig.address(q,"vat"));
        valid=chamber && !sample.empty() && !q.getString("species").isBlank() && steps>0 && grown>=0 && grown<steps;
        hatch=clock.cell("door","door");
        portions=q.getInt("feed_used");
        if (valid && portions>0 && clock.cell("feed","feed") && clock.owns(job,"EFFECT")
                && OpticalReceipt.units(job.inputs())==portions && job.outputs().isEmpty())
            for (var g:job.inputs()) tray.add(g);
    }

    @Override public boolean replaces(String model) {
        return model.endsWith("_sample") || model.endsWith("_clone");
    }

    private boolean born() { return clock.a.status.equals("born"); }

    private double step(long tick,float partial) {
        double t=clock.progress(tick,partial);
        if (t<0 || !valid || clock.paid<=0 || !(born() || clock.a.status.equals("grew"))) return -1;
        var push=clock.a.latest(tick,born()?"vat_born":"vat_step");
        int index=born()?steps:grown;
        if (index<1 || !clock.targets(push,"reader","vat") || push.slot()!=index-1 ||
                push.count()!=1 || push.value()!=clock.paid) return -1;
        if (portions>0) {
            var fed=clock.a.latest(tick,"vat_feed");
            if (index!=1 || tray.empty() || !clock.targets(fed,"feed","vat") || fed.count()!=portions) return -1;
        }
        return t;
    }

    @Override public float slide(String model,long tick,float partial) {
        if (!model.endsWith("_injector")) return Float.NaN;
        double t=step(tick,partial);
        return t<0 || born() || clock.q.getBoolean("occupied")?0:(float)(-4*stroke(t,.36,.46,.55,.63));
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        double t=step(f.tick,f.partial);
        boolean occupied=clock.q.getBoolean("occupied");
        boolean release=t>=0 && born();
        var reader=f.at("reader").add(-8.38,0,0);
        if (!sample.empty()) {
            f.place(sample,reader,.64,5.3,5.3,0,0,false);
            if (t>=0 && t<.46) {
                double scan=5.2*(during(t,0,.46)-.5);
                f.m.box(BodyMesh.light(0xff91ece3),reader.add(-.4,scan,0),.14,.18,5.9);
            }
        }
        clock.meter(f,new Vec3(-.4,-12,12),t>=.36 && t<=.63);
        if (hatch && clock.q.contains("door_open")) {
            var sensor=f.at("door").add(-8.47,6,7.6);
            boolean open=clock.q.getBoolean("door_open");
            f.m.box(release?BodyMesh.light(0xff91ece3):f.m.edge,sensor.add(0,open?2:0,0),.72,1.76,.65);
        }
        // A real passenger has priority over a platen. Never put a growing
        // model through a living entity or fabricate its walk out of the vat.
        if (occupied || release) return CarrierPose.replaced();
        if (!valid) return CarrierPose.PARKED;
        double lift=t<0?0:f.limit("travel_y")*stroke(t,.46,.69,.76,.99);
        if (t>=0 && t<.46 && portions>0 && !tray.empty()) feed(f,t);
        // Expose actual incremental growth through a section of the culture
        // below the tray. The volume does not count as another world actor.
        double amount=(grown-(t>=0?1-during(t,.48,.86):0))/steps;
        double height=7.3*unit(amount);
        if (height>.02) {
            var base=f.at("work").add(0,-9.25,0);
            f.m.post(f.m.brace.tint(0xff6dad96),base,base.y,base.y+height,3.42);
            f.s.ring(f.m.edge,base.add(0,height,0),X,Z,3.52,.18,.22);
        }
        if (t>.4 && t<.61) {
            var p=f.at("work");
            f.m.rod(BodyMesh.light(0xffadf7e4),new Vec3(p.x,-5.4,p.z),p.add(0,2.4+lift,0),.24);
        }
        return CarrierPose.turned(lift);
    }

    /** The four-sided native frame has no floor at its centre. Carry a
     * split-bottom hopper over the rim, lower it onto the two rails,
     * release the contents, then take the empty hopper back out. */
    private void feed(WorkshopFrame f,double t) {
        var from=f.at("inlet");
        double slide=stroke(t,0,.155,.38,.46);
        double drop=stroke(t,.155,.24,.32,.38);
        double open=stroke(t,.24,.278,.315,.33);
        var foot=from.add((f.at("work").x-from.x)*slide,-1.5-3*drop,0);
        double span=from.x-foot.x;
        if (span>.001) f.m.rod(f.m.shaft,foot.add(0,1.3,-1.35),from.add(0,-.2,-1.35),.118);
        for (int sign:new int[]{-1,1}) {
            double gap=1.18*open;
            double width=1.46-gap;
            f.m.box(f.m.brace,foot.add(0,.14,sign*(gap+width*.5)),2.94,.28,width);
            f.m.box(f.m.edge,foot.add(0,.87,sign*1.35),2.94,1.18,.21);
        }
        if (t>=.155 && t<=.38) {
            // Outer ends remain seated on the y=-19 rails at z=2 and 14.
            double length=4.58*stroke(t,.16,.235,.33,.38);
            for (int sign:new int[]{-1,1}) if (length>.001)
                f.m.box(f.m.shaft,new Vec3(8,-19.16,8+sign*(6-length*.5)),2.58,.32,length);
        }
        if (t<.315) {
            double fall=during(t,.271,.315);
            tray.draw(f,foot.add(0,.28-2.55*fall,0),2.64,2.16,2.62*stroke(t,0,.035,.301,.315));
        }
    }
}
