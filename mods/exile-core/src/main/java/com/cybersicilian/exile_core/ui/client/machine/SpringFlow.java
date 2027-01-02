package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.world.capture.SpringHouse;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** The roof and seep share one credited receipt. A held pump may still
 * collect water. A fitted route is shown by its own witnessed passage. */
final class SpringFlow {
    private SpringFlow() {}

    static CarrierPose draw(WorkshopFrame f) {
        var tank=SpringHouse.tank(f.s.master);
        int stored=tank.getFluidInTank(0).getAmount(),capacity=tank.getTankCapacity(0);
        if (capacity<=0) return CarrierPose.PARKED;
        var low=f.at("wet_min");
        var high=f.at("wet_max");
        var centre=low.lerp(high,.5);
        boolean ice=f.view.data().getBoolean("frozen");
        var gain=f.latest("spring_gain");
        ActivityPulse drain=null;
        for (var e:f.events) {
            if (e.count()<=0 || e.value()<0 || drain!=null && drain.serial()>e.serial()) continue;
            switch(e.type()) {
                case "spring_draw","spring_bucket","spring_route","spring_out" -> drain=e;
                default -> {}
            }
        }
        double progress=drain==null?0:drain.fraction(f.tick,f.partial);
        boolean dip=drain!=null && drain.type().equals("spring_bucket") && drain.from()!=null && !ice;
        int surface=stored;
        if (drain!=null && drain.value()==stored && !f.reduced && !ice) {
            double removed=during(progress,dip?.36:.05,dip?.76:.91);
            surface=(int)min((long)capacity,stored+round(drain.count()*(1-removed)));
        }
        double height=(high.y-low.y)*unit((double)surface/capacity);
        double level=low.y+height;
        if (surface>0)
            f.liquid(new FluidStack(Fluids.WATER,surface),new Vec3(centre.x,low.y+height*.5,centre.z),
                    high.x-low.x,height,high.z-low.z);
        if (gain!=null && gain.count()>0 && BlockPos.ZERO.equals(gain.to()) && !ice && !f.reduced) {
            var sample=f.activity.sample;
            if (sample.getLong("sampled")==gain.start() && sample.getInt("gained")==gain.count()) {
                double t=gain.fraction(f.tick,f.partial);
                if (sample.getInt("ground")>0 && surface>0) {
                    var p=f.at("seep").add(0,height+.018,0);
                    if (height>.2) f.s.ring(f.m.brace.tint(0xbfa3e4ed),p,X,Z,.4+4*t,.11,.027);
                }
                if (gain.value()>0 && gain.value()==sample.getInt("roof"))
                    runoff(f,gain,t,level);
            }
        }
        if (drain==null || drain.from()==null) return CarrierPose.PARKED;
        if (drain.type().equals("spring_out") && PhysicalRoute.cell(drain.from()).equals(f.at("spout"))
                && drain.to()!=null && drain.to().equals(drain.from().south()))
            pour(f,progress,drain.count());
        if (!dip || f.reduced) return CarrierPose.PARKED;
        double lower=stroke(progress,.0,.355,.53,.92);
        double before=low.y+(high.y-low.y)*unit(((double)drain.value()+drain.count())/capacity);
        // The pail is 17 px below its pivot. Lower on a straight rope and
        // return upright before swinging it toward the drawing hand.
        double shift=(max(low.y+.01,before-.62)-(f.at("pivot").y-17))*lower;
        double angle=f.limit("arc_deg")*stroke(progress,.86,.932,.942,1);
        var pivot=f.at("pivot");
        if (shift<-.001) f.m.post(f.m.frame,pivot,pivot.y+shift,pivot.y,.28);
        return new CarrierPose((float)angle,new Vec3(0,shift,0),0,0);
    }

    private static void runoff(WorkshopFrame f,ActivityPulse gain,double t,double floor) {
        // Registry identity is fixed by the only liquid this basin accepts.
        int lanes=min(gain.count(),f.s.detail?3:1);
        for (int i=0;i<lanes;i++) {
            double fall=(t*6+i*.38)%1;
            double y=30.5-(30.5-floor-.35)*fall*fall;
            int part=gain.count()/lanes+(i<gain.count()%lanes?1:0);
            f.liquid(new FluidStack(Fluids.WATER,part),new Vec3(-6+i*12,y,-7.8),.25,.66,.25);
        }
    }

    private static void pour(WorkshopFrame f,double t,int amount) {
        var nozzle=f.at("nozzle");
        double open=f.reduced?1:stroke(t,0,.14,.83,1);
        if (open<=0) return;
        double width=.44+min(1,amount/250.)*.68;
        double length=4.6*open;
        f.liquid(new FluidStack(Fluids.WATER,amount),nozzle.add(0,-.22-length*.5,0),width,length,width);
        f.m.rod(f.m.edge,nozzle.add(-1.3,2,-1.8),nozzle.add(1.3,2,-1.8),.17);
        var pivot=nozzle.add(1.3,2,-1.8);
        f.m.rod(f.m.shaft,pivot,pivot.add(0,cos(open*1.2)*1.7,sin(open*1.2)*1.7),.23);
    }
}
