package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.food.husbandry.PenWork.Action;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The retained rack and the troughs stay in world space. A measured carrier
 * only descends on a confirmed, still occupied stall. */
final class MilkingRail {
    private MilkingRail() {}

    private static Vec3 travel(WorkshopFrame f,Vec3 p,double t,boolean down) {
        if (t<=.21) return f.on("return_path",1-during(t,0,.21));
        var home=f.at("work");
        double x=home.x+(p.x-home.x)*during(t,.21,.61);
        double z=home.z+(p.z-home.z)*during(t,.61,.8);
        double y=down?home.y+(p.y-home.y)*during(t,.8,1):home.y;
        return new Vec3(x,y,z);
    }

    private static boolean occupied(WorkshopFrame f,Action a) {
        if (a.species().isEmpty()) return false;
        var world=f.s.master.getLevel();
        var pos=ActivityState.world(f.s.master,a.at());
        if (world==null || !world.hasChunkAt(pos)) return false;
        return !world.getEntitiesOfClass(Animal.class,new AABB(pos),animal -> animal.isAlive() &&
                BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()).toString().equals(a.species())).isEmpty();
    }

    static CarrierPose draw(WorkshopFrame f,@Nullable Action act,double t,boolean retry,PassCargo.Rack paid,
                            PassCargo.Rack reserved,PassCargo.Rack returned) {
        var dock=f.at("work");
        var tip=f.at("bin");
        var m=f.m;
        var rail=dock.add(0,f.limit("rail_bottom")-dock.y,0);
        String tool=act==null?"":act.tool();
        boolean egg=tool.equals("egg");
        boolean attend=act!=null && (egg || tool.equals("milk") || tool.equals("stew") || tool.equals("shear"));
        var rack=rail;
        if (attend) {
            double travel=stroke(t,0,.4,.58,.95);
            var pos=PhysicalRoute.cell(act.at());
            tip=travel(f,pos,travel,travel<=.8 || egg || occupied(f,act));
            // The beam stops at x76. Keep its anchor at x72 or closer.
            rack=new Vec3(min(f.at("trough_2").x,tip.x),rail.y,rail.z);
        } else if (retry || act!=null && !paid.empty()) {
            // No measured stall at this coordinate. Show only the actual
            // return to the rack. No proxy vessel at an adjacent animal.
            double part=retry?ease(t):during(t,.62,.95);
            tip=f.on("return_path",part);
        }
        m.box(m.frame,rack.add(0,-1,0),1.9,1.18,1.48);
        if (f.s.detail) {
            for (int d:new int[]{-1,1}) f.s.wheel(m.edge,rack.add(d*.54,-.39,.73),X,Y,.39,.25,
                    f.reduced?0:(rack.x-dock.x)/.39,0);
        }
        var shoulder=new Vec3(tip.x,rail.y-1,rail.z);
        var elbow=new Vec3(tip.x,shoulder.y,tip.z);
        m.rod(m.shaft,rack.add(0,-1,0),shoulder,.32);
        m.rod(m.brace,shoulder,elbow,.27);
        var head=tip.add(0,1.28,0);
        m.rod(m.shaft,elbow,head,.20);
        for (int d:new int[]{-1,1}) {
            var end=head.add(d*1.32,0,0);
            m.rod(m.shaft,head,end,.12);
            m.rod(m.brace,end,end.add(0,-1.7,0),.13);
        }
        // The fork fits a total of three pixels through the south rack gap.
        var floor=tip.add(0,-1.12,0);
        m.box(m.brace,floor.add(0,-.14,0),2.92,.28,2.87);
        for (int d:new int[]{-1,1}) m.box(m.edge,floor.add(d*1.33,.48,0),.24,.96,2.8);
        if (attend && !egg && t<.53) {
            var implement=PassCargo.goods(act.implement(),1);
            if (!implement.empty()) f.article(implement,floor.add(0,1.02,0),2.04);
            if (tool.equals("shear")) {
                double spread=.2+.56*(1-stroke(t,.4,.485,.5,.53));
                for (int d:new int[]{-1,1}) m.rod(m.edge,tip.add(-d*.36,0,-.97),tip.add(d*spread,0,1.27),.105);
            }
        }
        if (retry || act!=null && t>=(attend?.53:.62))
            paid.draw(f,floor,2.21,2.42,2.06*(1-during(t,.955,1)));
        waiting(f,dock.add(3.4,0,-4.25),reserved);
        waiting(f,dock.add(-3.4,0,-4.25),returned);
        return CarrierPose.replaced();
    }

    private static void waiting(WorkshopFrame f,Vec3 p,PassCargo.Rack rack) {
        if (rack.empty()) return;
        f.m.rod(f.m.shaft,p.add(0,-1.38,0),p.add(0,-1.38,-3.75),.21);
        f.m.box(f.m.frame,p.add(0,-1.23,0),3,.32,3);
        rack.draw(f,p.add(0,-1.07,0),2.82,2.82,2.38);
    }
}
