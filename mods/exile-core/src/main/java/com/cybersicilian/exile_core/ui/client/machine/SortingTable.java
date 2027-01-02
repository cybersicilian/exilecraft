package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.food.husbandry.PenWork.Action;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/** Closed processing station. Only the confirmed, prepared stacks emerge.
 * The bin remains the world's own block. End on its lid at y16. */
final class SortingTable {
    private SortingTable() {}

    static CarrierPose draw(WorkshopFrame f,@Nullable Action act,double t,boolean retry,
                            PassCargo.Rack paid,PassCargo.Rack waiting) {
        var m=f.m;
        boolean attend=act!=null && act.tool().equals("dress");
        double lift=attend?stroke(t,.15,.32,.63,.75):0;
        double travel=attend?stroke(t,.31,.58,.81,.98):0;
        var trolley=f.on("trolley",travel);
        var deck=f.at("crate").add(0,9.5,0);
        var west=new Vec3(f.at("first").x,deck.y,deck.z);
        var east=new Vec3(f.at("last").x,deck.y,deck.z);
        // Doors close before the carriage engages. Show neither a second
        // animal nor a decorative payload when a station is empty.
        double lock=attend?stroke(t,0,.13,.81,.98):0;
        for (int side:new int[]{-1,1}) {
            var c=west.add(side*(7.25-3.7*lock),1.78,5.18);
            m.box(m.frame,c,7.1,5.7,.39);
            m.box(m.edge,c.add(-side*3.2,0,.28),.5,5.5,.24);
            if (f.s.detail) m.rod(m.brace,c.add(-3,2.4,.2),c.add(3,-2.4,.2),.21);
        }
        double y=17.5+2.75*lift;
        var tray=new Vec3(trolley.x,y,trolley.z);
        for (double side:new double[]{-1,1}) {
            var a=trolley.add(side*1.17,-3.5,0);
            var b=tray.add(side*1.17,-1.1,0);
            m.rod(m.shaft,a,b,.104);
            m.box(m.brace,b,.42,.28,2.8);
        }
        if (attend && !paid.empty() && t>=.47 && t<.63) {
            m.box(m.edge,tray.add(0,-1.29,0),2.88,.28,2.88);
            paid.draw(f,tray.add(0,-1.15,0),1.95,2.46,2.18);
        }
        // Lower at the second table before moving horizontally. A retry
        // opens only the terminal shuttle and never advances the trolley.
        if (!paid.empty() && (retry || attend && t>=.63)) {
            double move=retry?during(t,0,.95):during(t,.75,.95);
            var p=retry?west.lerp(deck,move):new Vec3(east.x,y,east.z).lerp(deck,move);
            double open=1-during(t,.95,1);
            m.box(m.shaft,p.add(0,-1.36,0),2.96,.28,2.94);
            paid.draw(f,p.add(0,-1.22,0),2.66,2.62,2.4*open);
        }
        if (!waiting.empty()) {
            var shelf=west.add(0,-1.31,-3.45);
            m.box(m.brace,shelf,2.95,.34,2.92);
            m.bar(m.frame,shelf,west.add(0,-1.31,0),.42,.32);
            waiting.draw(f,shelf.add(0,.17,0),2.68,2.66,2.5);
        }
        return CarrierPose.turned(f.limit("travel_x")*travel);
    }
}
