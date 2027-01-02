package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** One paid delivery may be smaller than a unit. The gas diaphragm, stopped
 * auger, retained digestate and ejection drawer use different observations. */
final class DigesterDrive implements WorkRig {
    private final ActivityState state;
    private final long start;
    private final int span,gas,units,solids;
    private final boolean hatch,dome,outlet;
    private final double loaded,pressure;
    private final FluidStack sample;

    DigesterDrive(ActivityState a) {
        state=a;
        var q=a.sample;
        start=q.contains("start",Tag.TAG_LONG)?q.getLong("start"):-1;
        span=q.getInt("transfer");
        hatch=match("hatch","hatch");
        dome=match("dome","dome");
        outlet=match("outlet","sludge");
        gas=dome?max(0,q.getInt("gas_added")):0;
        units=max(0,q.getInt("completed"));
        solids=outlet?max(0,q.getInt("sludge_items")):0;
        float load=q.getFloat("load");
        loaded=q.getInt("capacity")>0 && Float.isFinite(load)?unit(load/q.getInt("capacity")):0;
        pressure=dome?a.fill("stored_mb","gas_capacity"):0;
        var id=ResourceLocation.tryParse(q.getString("fluid"));
        var actual=id==null?Fluids.EMPTY:BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY);
        sample=actual==Fluids.EMPTY || gas==0?FluidStack.EMPTY:new FluidStack(actual,gas);
    }

    private boolean match(String field,String seat) {
        BlockPos p=WorkRig.address(state.sample,field);
        return p!=null && PhysicalRoute.cell(p).equals(state.route.at(seat));
    }

    @Override public boolean replaces(String model) {
        return model.equals(state.route.model()+"_load");
    }

    @Override public float slide(String model,long tick,float partial) {
        return model.equals(state.route.model()+"_relief")?(float)(3*pressure):Float.NaN;
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        boolean time=start>=0 && f.tick>=start && span>=20 && span<=100 && f.tick-start<span;
        double t=time?unit((f.tick-start+(double)f.partial)/span):0;
        boolean receipt=time && f.current && f.job.start()==start && f.job.period()==span
                && f.job.destination().equals("CHUTE");
        int batches=receipt && hatch?f.job.inputs().size():0;
        boolean turning=time && (gas>0 || batches>0);
        double turn=turning?TAU*during(t,0,.88):0;
        if (batches>0 && t<.34) {
            double feed=t/.34*batches;
            int slot=min(batches-1,(int)feed);
            var in=f.job.inputs().get(slot);
            var p=f.on("feed",ease(feed-slot));
            f.article(in,p,min(2.92,1.62+.32*sqrt(in.units())));
        }
        for (var e:f.events) {
            if (!e.type().equals("digester_feed") || !BlockPos.ZERO.equals(e.to()) ||
                    e.sample().isEmpty() || e.count()<1 || f.paired(e,true)) continue;
            // A direct hand action is at the valve. No second flight from H.
            double u=e.fraction(f.tick,f.partial);
            var p=new Vec3(8,8,17.45+3*(1-ease(u)));
            f.m.box(f.m.frame,p.add(0,-1.26,0),2.72,.18,2.72);
            f.article(new Goods(e.sample(),e.count()),p,2.34);
        }
        drive(f,turn,t,time);
        if (receipt && solids>0) release(f,t);
        return CarrierPose.turned(f.reduced?0:toDegrees(turn));
    }

    private void drive(WorkshopFrame f,double turn,double t,boolean time) {
        var m=f.m;
        var axis=f.at("pivot");
        var nose=axis.add(-5,0,0);
        m.rod(m.shaft,nose,axis,.57);
        f.s.wheel(m.edge,nose,Y,Z,2.2,.92,f.reduced?0:turn,8);
        // A progressive screw along the lower feed shaft. Only the visible
        // stub is drawn. The rest lies inside the sealed vessel.
        if (f.s.detail && loaded>0) for (int i=0;i<9;i++) {
            double angle=(f.reduced?0:turn)+i*PI*.25;
            var radial=radial(Y,Z,angle);
            var flank=X.cross(radial);
            f.s.block(m.brace,axis.add(-.72-.39*i,0,0).add(radial.scale(.91)),
                    X.scale(.13),radial.scale(.5),flank.scale(.45));
        }
        var face=f.at("work");
        var base=face.add(0,-2,7.52);
        m.box(m.frame,base.add(0,5,0),3.55,10.45,.74);
        m.box(m.shaft,base.add(-.72,5,.46),1.27,10,.32);
        if (loaded>0) m.box(m.edge.tint(0xff537842),base.add(-.72,5*loaded,.68),.97,10*loaded,.24);
        if (dome) f.s.meter(base.add(.88,.46,.64),base.add(.88,9.54,.64),pressure,m.brace,m.edge,.55);
        if (gas>0 && time) {
            double lift=stroke(t,.16,.37,.7,.91);
            var valve=base.add(.85,10.62+.93*lift,.12);
            m.rod(m.shaft,base.add(.85,10,0),valve,.36);
            m.box(m.edge,valve,1.58,.42,1.32);
            if (!sample.isEmpty() && lift>.01)
                f.liquid(sample,base.add(.65,1+8*during(t,.23,.83),1.35),.55,lift,.55);
        }
        float sludge=state.sample.getFloat("sludge");
        if (Float.isFinite(sludge) && sludge>0) {
            var catchment=base.add(-.8,-1.08,0);
            m.box(m.brace,catchment,2.15,1.38,1.37);
            m.box(m.frame.tint(0xff795133),catchment.add(0,0,.74),1.8*min(1,sludge),1,.19);
        }
        if (units>0 && time) {
            var pin=base.add(0,10.56,0);
            m.rod(m.edge,pin,pin.add(-.52,stroke(t,.42,.5,.73,.87),0),.18);
        }
    }

    private void release(WorkshopFrame f,double t) {
        if (t<.52 || t>=.97) return;
        var stock=new PassCargo.Rack(4);
        int left=solids;
        for (var g:f.job.outputs()) {
            int n=min(left,f.remaining(g));
            if (n>0) stock.add(WorkshopFrame.part(g,n));
            left-=n;
        }
        if (stock.empty()) return;
        var plate=f.at("release").lerp(f.at("drop"),during(t,.52,.79));
        var p=plate.lerp(f.at("bin"),during(t,.79,.95));
        var m=f.m;
        double gate=stroke(t,.72,.79,.94,.97);
        for (double sign:new double[]{-1,1}) {
            double w=1.5*(1-gate);
            if (w>.002) m.box(m.shaft,plate.add(sign*(1.5-w*.5),-1.34,0),w,.32,2.9);
        }
        m.rod(m.brace,f.at("release").add(-1.32,0,0),plate.add(-1.32,0,0),.16);
        stock.draw(f,p.add(0,-1.18,0),2.21,2.78,2.44);
    }
}
