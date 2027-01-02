package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.greenhouse.BedWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** The louvre follows the actual kept vent. Watering and hydroponics are
 * different operations, with independent receipt clocks and paid sources. */
final class BedService implements WorkRig {
    record Wet(Vec3 bed,@Nullable Vec3 origin) {}
    record Dose(Vec3 tray,Vec3 food,Goods powder,@Nullable Vec3 tank,FluidStack liquid,int fresh) {}
    private final List<Wet> spray;
    private final List<Dose> feed;
    private final Vec3 first,last;
    private final double rail;

    BedService(ActivityState a) {
        var route=a.route;
        first=route.at("first");
        last=route.at("last");
        rail=route.run("rail_0").path().getFirst().y;
        spray=water(route,a.sample);
        feed=trays(route,a.sample);
    }

    private static List<Wet> water(PhysicalRoute route,CompoundTag q) {
        var positions=q.getLongArray("wet");
        var from=q.getLongArray("wet_from");
        var known=q.getIntArray("wet_known");
        if (positions.length!=from.length || from.length!=known.length) return List.of();
        var result=new ArrayList<Wet>();
        var used=new HashSet<Long>();
        for (int i=0;i<positions.length;i++) {
            var soil=BlockPos.of(positions[i]);
            if (!WorkRig.inside(route,soil) || !used.add(positions[i])) continue;
            var source=PhysicalRoute.cell(BlockPos.of(from[i]));
            var origin=known[i]==1 && source.equals(route.at("work"))?source:null;
            result.add(new Wet(PhysicalRoute.cell(soil),origin));
        }
        return List.copyOf(result);
    }

    private static List<Dose> trays(PhysicalRoute route,CompoundTag q) {
        var trays=q.getLongArray("trays");
        var fresh=q.getIntArray("pumped");
        var food=WorkRig.address(q,"food");
        var tank=WorkRig.address(q,"tank");
        int cost=q.getInt("dose");
        if (trays.length!=fresh.length || cost<=0 || q.getInt("doses")<=0 || !WorkRig.inside(route,food))
            return List.of();
        var result=new ArrayList<Dose>();
        var used=new HashSet<Long>();
        for (int i=0;i<trays.length;i++) {
            var at=BlockPos.of(trays[i]);
            if (!WorkRig.inside(route,at) || fresh[i]<0 || fresh[i]>cost || !used.add(trays[i])) continue;
            var nutrient=PassCargo.goods(BedWork.nutrient(q,i),1);
            var id=ResourceLocation.tryParse(BedWork.fluid(q,i));
            var fluid=id==null?Fluids.EMPTY:BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY);
            var water=fluid==Fluids.EMPTY?FluidStack.EMPTY:new FluidStack(fluid,cost);
            var inlet=fresh[i]>0 && WorkRig.inside(route,tank)?PhysicalRoute.cell(tank):null;
            result.add(new Dose(PhysicalRoute.cell(at),PhysicalRoute.cell(food),nutrient,inlet,water,fresh[i]));
        }
        return List.copyOf(result);
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        var q=f.activity.sample;
        boolean run=q.getBoolean("running");
        double wet=run?WorkRig.phase(q,"spray",f.tick,f.partial):-1;
        double dose=run?WorkRig.phase(q,"feed",f.tick,f.partial):-1;
        sprinkler(f,wet);
        dosing(f,dose);
        controls(f);
        return CarrierPose.turned(q.getBoolean("vent")?f.limit("arc_deg"):0);
    }

    private void sprinkler(WorkshopFrame f,double t) {
        var m=f.m;
        boolean active=t>=0 && t<.94 && !spray.isEmpty();
        var inlet=f.at("work");
        var riser=new Vec3(inlet.x,rail,-1.6);
        m.rod(m.brace,new Vec3(inlet.x,11,-1.6),riser,.46);
        m.rod(m.edge,new Vec3(inlet.x,11,0),new Vec3(inlet.x,11,-1.6),.42);
        int count=(int)f.limit("columns");
        // Small rooms have a short manifold. The longer galleries use a
        // trolley, with an additional pressure branch for the widest bed.
        for (var name:List.of("rail_0","rail_1")) {
            var railPath=f.route.run(name);
            m.rod(m.frame,railPath.at(0).add(0,0,-7),railPath.at(1).add(0,0,6.4),.41);
        }
        m.rod(m.brace,new Vec3(first.x,rail,-1.6),new Vec3(last.x,rail,-1.6),.47);
        double index=active?spray.size()*t/.94:0;
        int n=active?min(spray.size()-1,(int)index):-1;
        Wet wet=n<0?null:spray.get(n);
        Vec3 home=new Vec3((first.x+last.x)*.5,rail,last.z);
        Vec3 previous=n>0?spray.get(n-1).bed():home;
        double u=active?index-n:0;
        var next=active?wet.bed():home;
        if (!active && t>=.94 && !spray.isEmpty()) {
            previous=spray.getLast().bed();
            u=.42*during(t,.94,1);
        }
        var spot=previous.lerp(next,f.reduced?1:during(u,0,.42));
        double z=count==3?last.z:spot.z;
        var left=new Vec3(first.x,rail,z);
        var right=new Vec3(last.x,rail,z);
        m.rod(m.shaft,left,right,.53);
        if (count==7) m.rod(m.edge,left.add(0,.79,0),right.add(0,.79,0),.29);
        if (count>3) for (var p:List.of(left,right))
            f.s.wheel(m.brace,p.add(0,1.06,0),Y,Z,.75,.55,f.reduced?0:(z-last.z)/.75,0);
        var head=new Vec3(spot.x,rail,spot.z);
        if (count==3) m.rod(m.shaft,new Vec3(spot.x,rail,z),head,.35);
        m.box(m.frame,head,2.7,1.1,1.85);
        double open=active?stroke(u,.42,.55,.85,1):0;
        var nozzle=head.add(0,-1.25-.57*open,0);
        m.rod(m.edge,head,nozzle,.52);
        if (open<=0) return;
        if (wet.origin()!=null) {
            var valve=riser.add(0,-3,0);
            m.rod(m.frame,valve,valve.add(1.46*open,.82,0),.26);
        }
        // A wetting costs a fraction of a cauldron level. Do not invent an
        // mB debit or depict a fresh inlet from a retained soil credit.
        var water=m.edge.tint(0xff67afcf);
        double target=wet.bed().y+7.98;
        double h=nozzle.y-target;
        if (h<=0) return;
        for (int i=-1;i<=1;i++) {
            var end=new Vec3(nozzle.x+i*1.55,target,nozzle.z+.62*abs(i));
            if (f.reduced) m.rod(water,nozzle,end,.12);
            else {
                double drop=(u*4+i*.23+1)%1;
                m.rod(water,nozzle.lerp(end,drop),nozzle.lerp(end,min(1,drop+.23)),.15);
            }
        }
        m.box(water,new Vec3(nozzle.x,target,nozzle.z),2.3*open,.095,1.3*open);
    }

    private void dosing(WorkshopFrame f,double t) {
        if (t<0 || feed.isEmpty()) return;
        double index=t*feed.size();
        int n=min(feed.size()-1,(int)index);
        double u=index-n;
        var d=feed.get(n);
        var m=f.m;
        var point=d.tray().add(-4.8,8.44,4.8);
        var mixing=point.add(0,1.8,0);
        m.box(m.brace,mixing,1.64,.46,1.64);
        m.rod(m.shaft,mixing,point,.36);
        // Four doses can be funded from a prior reserve. Only the newly
        // pumped fraction is transported from a known tank.
        if (u<.65) {
            if (d.tank()!=null && !d.liquid().isEmpty()) {
                var water=d.liquid().copyWithAmount(d.fresh());
                lift(f,d.tank(),mixing.add(.64,.53,0),u/.65,Goods.EMPTY,water);
            }
            if (!d.powder().empty()) lift(f,d.food(),mixing.add(-.64,.53,0),u/.65,d.powder(),FluidStack.EMPTY);
        } else if (!d.liquid().isEmpty()) {
            double drop=during(u,.65,.96);
            f.liquid(d.liquid(),mixing.lerp(point,drop).add(.72,0,0),.46,.95,.46);
            m.rod(m.edge,mixing,mixing.add(1.35*cos(drop*PI),0,1.35*sin(drop*PI)),.17);
        }
    }

    private void lift(WorkshopFrame f,Vec3 cell,Vec3 end,double t,Goods item,FluidStack fluid) {
        var start=cell.add(.5,8.65,.5);
        double h=rail-2;
        var crown=new Vec3(start.x,h,start.z);
        var top=new Vec3(end.x,h,end.z);
        var p=t<.23?start.lerp(crown,during(t,0,.23)):
              t<.76?crown.lerp(top,during(t,.23,.76)):top.lerp(end,during(t,.76,1));
        if (!item.empty()) {
            f.m.rod(f.m.brace,crown,top,.19);
            f.m.rod(f.m.shaft,new Vec3(p.x,h,p.z),p,.09);
            f.m.box(f.m.edge,p.add(0,-.53,0),1.12,.15,1.12);
            f.article(item,p,.91);
        } else {
            f.m.rod(f.m.shaft,start,crown,.29);
            f.m.rod(f.m.shaft,crown,top,.29);
            f.m.rod(f.m.shaft,top,end,.29);
            f.liquid(fluid,p,.82,.82,.82);
        }
    }

    private void controls(WorkshopFrame f) {
        var valve=f.at("work").add(0,2,-8.72);
        f.m.box(f.m.brace,valve,2.86,1.4,1.26);
        for (var e:f.events) {
            double t=e.fraction(f.tick,f.partial);
            if (e.count()<=0) continue;
            switch (e.type()) {
                case "house_fuel" -> {
                    if (!BlockPos.ZERO.equals(e.to()) || e.sample().isEmpty() || f.paired(e,true)) continue;
                    var fire=f.at("stove").add(0,0,8.8+2*(1-ease(t)));
                    f.m.box(f.m.frame,fire.add(0,-1.18,0),3,.26,2.44);
                    f.article(new Goods(e.sample(),e.count()),fire,2.1);
                }
                case "cistern_fill" -> {
                    if (e.to()==null || !PhysicalRoute.cell(e.to()).equals(f.at("work")) || f.paired(e,true)) continue;
                    f.liquid(new FluidStack(Fluids.WATER,e.count()),valve.add(.82,1.5-t,0),.39,.96,.39);
                }
                case "cistern_draw" -> {
                    if (e.from()!=null && PhysicalRoute.cell(e.from()).equals(f.at("work")))
                        f.s.wheel(f.m.edge,valve.add(0,0,-.78),X,Y,1.16,.3,f.reduced?0:TAU*ease(t),0);
                }
                case "tray_spend" -> {
                    if (!WorkRig.inside(f.route,e.from()) || !e.from().above().equals(e.to())) continue;
                    var root=PhysicalRoute.cell(e.from()).add(-4.8,8.5,4.8);
                    f.m.rod(f.m.edge,root,root.add(0,1.2*stroke(t,0,.22,.55,1),0),.23);
                }
            }
        }
    }
}
