package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import net.minecraft.world.phys.Vec3;

/** A pivoting latch, guides and lift frame around the original kept hatch.
 * A kiln cannot consume a virtual second piece. Only its own shelf renderer
 * shows the load, including before and after a firing. */
final class KilnGuide {
    private KilnGuide() {}

    static CarrierPose draw(WorkshopFrame f,KilnHatchBlockEntity hatch) {
        var state=f.activity.sample;
        int width=(int)f.limit("width");
        boolean held=state.getBoolean("held") || hatch.damped();
        boolean firing=state.getBoolean("lit") && hatch.lit() && !held;
        double progress=f.activity.fill("left","total");
        var guide=f.s.inset?null:KilnTray.incoming(hatch,f.activity,f.tick,f.partial);
        var event=f.latest("kiln_load");
        var pickup=f.latest("kiln_out");
        double door=0;
        boolean outgoing=false;
        long serial=-1;
        for (var e:f.events) {
            if (e.count()<1 || e.item()==null) continue;
            boolean input=e.type().equals("kiln_load");
            if (!input && !e.type().equals("kiln_out")) continue;
            if (!ThermalMotion.matches(e,f.activity,input) || e.serial()<=serial) continue;
            serial=e.serial();
            outgoing=!input;
            double t=e.fraction(f.tick,f.partial);
            door=f.reduced?1:stroke(t,.0,.145,.874,1);
        }
        if (firing) door=0;
        hatch(f,width,door,held);
        if (guide!=null) shelves(f,guide,width);
        if (event!=null && event.value()<0 && ThermalMotion.matches(event,f.activity,true)) {
            // Hidden additions still trip the latch. A larger stack does
            // not consume another shelf slot after the visible cap.
            var witness=f.at("hinge").add(0,5.4,.45);
            f.m.box(f.m.edge,witness.add(0,.46*door,0),1.2,.67,.82);
        }
        if (outgoing && pickup!=null && pickup.value()>=0 && !hatch.lit()) {
            int room=16*width*width*width;
            if (pickup.value()<room) {
                var destination=KilnTray.local(f.route,(int)pickup.value(),f.activity.turn);
                var arm=f.at("hatch").add(0,-3.8,8+4.9*door);
                tray(f,arm,f.limit("piece_width")+.6);
                var pin=f.at("hinge").add(0,-4.8,.65);
                f.m.rod(f.m.frame,pin,arm,.175);
                dial(f,destination,pin);
            }
        }
        firebox(f,firing,held,progress);
        // The last leg may belong to a courier with an existing carried
        // stack. Signal arrival at the real bin, never emit an extra stack.
        for (var e:f.events) {
            if ((!e.type().equals("kiln_bin") && !e.type().equals("kiln_return"))
                    || e.count()<1 || e.item()==null || e.from()==null || e.to()==null
                    || e.from().equals(e.to())) continue;
            var at=PhysicalRoute.cell(e.to());
            if (at.distanceTo(f.at("hatch"))>64) continue;
            var pin=at.add(0,8.4,0);
            double t=e.fraction(f.tick,f.partial);
            double span=f.reduced?1:stroke(t,0,.12,.59,1);
            f.m.box(f.m.frame,pin,2.6,.38,.8);
            f.m.box(f.m.edge,pin.add((span-.5)*1.82,.33,0),.75,.29,.59);
        }
        double angle=firing?f.limit("arc_deg")*(.27+.73*progress):0;
        return CarrierPose.turned(angle);
    }

    private static void hatch(WorkshopFrame f,int width,double opened,boolean banked) {
        int side=(int)f.limit("hand");
        var pivot=f.at("hinge").add(0,0,.68);
        double angle=opened*PI*.47;
        var right=X.scale(-side*cos(angle)).add(Z.scale(sin(angle)));
        var normal=right.cross(Y);
        var m=f.m;
        m.rod(m.shaft,pivot.add(0,-6.7,0),pivot.add(0,6.7,0),.34);
        for(int k:new int[]{-1,1}) {
            var axle=pivot.add(0,k*5.64,0);
            f.s.block(m.frame,axle.add(right.scale(6.95)),right.scale(6.95),Y.scale(.36),normal.scale(.24));
            m.rod(m.edge,axle.add(0,-.63,0),axle.add(0,.63,0),.44);
        }
        var lock=pivot.add(right.scale(13.74));
        m.rod(m.shaft,lock.add(0,-5.64,0),lock.add(0,5.64,0),.38);
        var latch=lock.add(0,1.96,0);
        m.rod(m.edge,latch,latch.add(right.scale(banked?.1:1.13)).add(0,banked?-2.1:-.2,.21),.24);
        if (width>=2) {
            var guide=pivot.add(-13.65*side,-3.84,.2);
            f.s.wheel(m.edge,guide,X,Y,width>=4?1.53:1.07,.33,-side*TAU*opened,10);
            m.rod(m.shaft,guide,guide.add(0,0,3.2*opened),.192);
        }
    }

    private static void shelves(WorkshopFrame f,KilnTray moving,int width) {
        var pallet=moving.place.add(0,-.355,0);
        var entry=f.at("inlet").add(0,-.355,0);
        double wide=f.limit("piece_width")+.56;
        tray(f,pallet,wide);
        var upright=entry.add(f.limit("hand")*wide*.47,0,0);
        var edge=pallet.add(f.limit("hand")*wide*.47,0,0);
        var stop=new Vec3(upright.x,edge.y,upright.z);
        var turn=new Vec3(stop.x,stop.y,edge.z);
        f.m.rod(f.m.frame,upright,stop,.19);
        f.m.rod(f.m.edge,stop,turn,.15);
        f.m.rod(f.m.shaft,turn,edge,.18);
        if (width>=3 && f.s.detail) {
            var cog=f.at("hinge").add(0,6.31,.37);
            dial(f,moving.settled,cog);
            if (width>=4) {
                var up=upright.add(0,4,0);
                f.m.rod(f.m.shaft,up,up.add(0,0,-3),.23);
                f.s.wheel(f.m.edge,up,X,Y,1.15,.36,moving.slide*TAU*2*f.limit("hand"),12);
                if (width==5) {
                    var hoist=up.add(0,2.55,0);
                    f.s.wheel(f.m.frame,hoist,X,Y,.97,.32,-moving.slide*TAU*2,8);
                    f.m.rod(f.m.edge,hoist,stop,.14);
                }
            }
        }
    }

    private static void tray(WorkshopFrame f,Vec3 centre,double width) {
        // The kept renderer draws a flat item on a four-pixel shelf pitch.
        f.m.box(f.m.frame,centre,width,.29,width);
        for(int side:new int[]{-1,1}) f.m.box(f.m.edge,centre.add(side*(width/2-.14),.22,0),.22,.39,width);
    }

    private static void dial(WorkshopFrame f,Vec3 shelf,Vec3 mount) {
        double rise=(shelf.y-f.at("shelf_min").y)/max(1,f.at("shelf_max").y-f.at("shelf_min").y);
        var low=mount.add(0,-1.3,.7);
        f.s.meter(low,low.add(0,2.6,0),rise,f.m.frame,f.m.edge,.72);
    }

    private static void firebox(WorkshopFrame f,boolean lit,boolean held,double left) {
        var hatch=f.at("hatch");
        var port=hatch.add(5.68,-6.65,8.62);
        var fuel=f.latest("kiln_fuel");
        if (fuel!=null && fuel.item()!=null && fuel.count()>0 && ThermalMotion.matches(fuel,f.activity,true)) {
            double t=fuel.fraction(f.tick,f.partial);
            if (!f.reduced) {
                var stack=fuel.sample();
                if (!stack.isEmpty()) f.s.item(stack,port.add(0,0,3*(1-t)),(float)(2.1*(1-t)),true);
            }
        }
        f.m.box(f.m.frame,port,1.19,1.09,.36);
        var join=port.add(0,.76,.34);
        f.m.rod(f.m.shaft,port,join,.114);
        if (lit) {
            var glow=BodyMesh.light(0xfff09643);
            f.m.box(glow,port.add(0,0,.23),.85,.53,.12);
            f.s.meter(join,join.add(0,2.45,0),1-left,f.m.frame,glow,.73);
        } else if (held) f.m.box(f.m.edge,join.add(0,0,.24),1.45,.31,.28);
    }
}
