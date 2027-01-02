package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

/** Passive settling, drum feed and powered compression share a dispatch
 * but have independent budgets. A drain retry never works the rake. */
final class SettlingPress implements WorkRig {
    private static final TagKey<Item> WET=TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_core","sewage"));
    private final OpticalReceipt clock;
    private final PassCargo.Rack wet=new PassCargo.Rack(6), dry=new PassCargo.Rack(6);
    private final Goods result;
    private final boolean press,drain,feed;
    private final double solids,sludge;

    SettlingPress(ActivityState a,Job job) {
        clock=new OpticalReceipt(a);
        var q=a.sample;
        int capacity=q.getInt("capacity");
        float actual=q.getFloat("solids");
        solids=capacity>0 && Float.isFinite(actual)?unit(actual/capacity):0;
        sludge=a.fill("sludge","capacity");
        boolean receipt=clock.owns(job,"CHUTE");
        long water=OpticalReceipt.volume(job);
        drain=receipt && clock.cell("water","water") && water>0 && water==q.getInt("water_mb")
                && q.getInt("retry_mb")>=0 && q.getInt("retry_mb")<=water;
        int sewage=q.getInt("sewage"),scraps=q.getInt("scraps"),added=q.getInt("added_sludge");
        long liquids=0;
        for (var g:job.inputs()) if (g.sample().is(WET)) liquids+=g.units();
        feed=receipt && clock.cell("inlet","hopper") && sewage>=0 && scraps>=0 && added>=0
                && liquids==sewage && liquids+scraps+added==OpticalReceipt.units(job.inputs());
        if (feed) for (var g:job.inputs()) (g.sample().is(WET)?wet:dry).add(g);
        int count=q.getInt("pressed");
        var item=ResourceLocation.tryParse(q.getString("product"));
        press=receipt && count>0 && clock.paid>0 && (q.getInt("spent_solids")>0 || q.getInt("spent_sludge")>0)
                && clock.cell("press","press") && clock.cell("outlet","solids")
                && item!=null && job.outputs().size()==1 && OpticalReceipt.units(job.outputs())==count
                && item.equals(BuiltInRegistries.ITEM.getKey(job.outputs().getFirst().sample().getItem()));
        result=press && job.unshipped().size()==1?job.unshipped().getFirst():Goods.EMPTY;
    }

    @Override public float level(String model,float prior) {
        return model.endsWith("_sludge")?(float)sludge:prior;
    }

    @Override public float slide(String model,long tick,float partial) {
        if (!model.endsWith("_sieve")) return Float.NaN;
        double t=clock.progress(tick,partial);
        return dry.empty() || t<0?0:(float)(4*stroke(t,.22,.36,.44,.6));
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        double t=clock.delivery(f);
        var drum=f.at("drum").add(0,10,16.44);
        f.s.meter(drum,drum.add(0,10,0),solids,f.m.frame,f.m.edge,.81);
        clock.meter(f,new Vec3(13,20,0.5),press && t>=.3 && t<.81);
        if (t<0) return CarrierPose.PARKED;
        if (!wet.empty()) {
            feed(f,wet,"feed",during(t,0,.23));
            double u=stroke(t,.13,.28,.37,.55);
            var centre=f.at("settle").add(0,14,0);
            var edge=radial(X,Z,u*1.42-.71);
            f.m.post(f.m.shaft,centre,centre.y,centre.y+1,.52);
            f.s.block(f.m.edge,centre,edge.scale(9),Y.scale(.28),edge.cross(Y).scale(.205));
        }
        if (!dry.empty()) {
            feed(f,dry,"organic",during(t,wet.empty()?0:.23,.46));
            double turn=during(t,.2,.58);
            if (turn>0 && turn<1)
                f.s.wheel(f.m.shaft,f.at("drum").add(0,8,16.6),X,Y,3.25,1,turn*TAU,8);
        }
        if (drain && !f.job.undrained().isEmpty()) {
            // The separator is sealed. The sight is at the outlet, after settlement.
            double start=clock.q.getInt("retry_mb")>0?0:.37;
            double v=stroke(t,start,start+.11,.74,.9);
            var p=f.at("water").add(0,8.55,-6.8);
            if (v>0) f.liquid(f.job.undrained().getFirst(),p.add(0,1.5*v,0),1.15,3*v,1.15);
        }
        if (!press) return CarrierPose.PARKED;
        double slide=f.limit("stroke_limit")*stroke(t,.46,.60,.68,.8);
        if (t>=.27 && t<1) compact(f,t,slide);
        return CarrierPose.turned(-slide);
    }

    private void feed(WorkshopFrame f,PassCargo.Rack rack,String route,double u) {
        if (u<=0 || u>=1) return;
        var p=f.on(route,u);
        var base=new Vec3(p.x,f.limit("feed_top"),p.z);
        f.m.box(f.m.brace,base.add(0,.15,0),2.94,.3,2.94);
        rack.draw(f,base.add(0,.3,0),2.84,2.84,2.68*stroke(u,0,.12,.86,1));
    }

    private void compact(WorkshopFrame f,double t,double slide) {
        var p=t<.8?f.on("compact",during(t,.27,.45)):f.on("discharge",during(t,.81,.97));
        double crush=t>=.60?1:max(0,slide-f.limit("contact_stroke"));
        double h=(f.limit("contact_height")-crush)*stroke(t,.27,.33,.96,1);
        double y=f.limit("deck_top");
        if (h<=.002) return;
        if (t<.68) {
            // Press a compact of the paid solids. The retained tank may
            // already contain the next charge and is never sampled here.
            var bed=f.m.frame.tint(clock.q.getInt("spent_sludge")>0?0xff937043:0xff735445);
            f.m.box(bed,new Vec3(p.x,y+h*.5,p.z),2.42+.42*crush,h,2.62);
        } else if (!result.empty()) {
            f.place(result,new Vec3(p.x,y+h*.5,p.z),2.84,h,2.62,0,0,false);
        }
    }
}
