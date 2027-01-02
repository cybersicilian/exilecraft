package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.soil.gantry.GantryPass;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/** Common return carriage, two independently held lots. Local pixels.
 * The pickup must go around the back edge of the four-pixel beam. */
final class CropTool {
    private final WorkshopFrame f;
    private final BodyMesh m;
    private final Vec3 seat;

    CropTool(WorkshopFrame f,Vec3 seat) {
        this.f=f;
        this.m=f.m;
        this.seat=seat;
    }

    void drive(double reel,Vec3 carrier,double direction) {
        double wind=f.reduced?0:direction*reel;
        var winch=f.at("pivot");
        var far=f.at("first");
        var end=f.at("last");
        // The headstock and crate already occupy the south beam. Take the
        // two return ropes over a countershaft behind it, above the load.
        var hub=winch.add(-8.5,0,0);
        var upper=new Vec3(hub.x,27.75,-1.65);
        if (f.s.detail) {
            m.rod(m.shaft,hub,winch.add(-4.5,0,0),.52);
            f.s.wheel(m.edge,hub,Y,Z,2,.55,wind/3.25,0);
            f.s.wheel(m.edge,upper,Y,Z,1,.45,wind/1.625,0);
            var perp=X.cross(upper.subtract(hub)).normalize();
            for (int d:new int[]{-1,1})
                m.bar(m.brace,hub.add(perp.scale(d*2)),upper.add(perp.scale(d)),.22,.54);
        }
        for (int d:new int[]{-1,1}) {
            double x=(d<0?far.x:end.x)+d*9.5;
            var brake=new Vec3(x,upper.y,upper.z);
            var tip=new Vec3(x,upper.y,far.z-5);
            m.rod(m.shaft,upper,brake,.34);
            f.s.wheel(m.edge,brake,Y,Z,1.35,.72,wind/1.35,0);
            f.s.wheel(m.brace,tip,Y,Z,1.35,.72,wind/1.35,0);
            m.rod(m.frame,tip,tip.add(d*6.5,-11.75,0),.63);
            m.rod(m.frame,brake,new Vec3(x+d*6,28,0),.58);
            for (double dy:new double[]{-1.35,1.35})
                m.rod(m.shaft,tip.add(0,dy,0),brake.add(0,dy,0),.16);
            // Twin clamps translate together with the original carriage.
            var clutch=new Vec3(x,upper.y-1.35,seat.z);
            m.box(m.edge,clutch,1.16,.74,2.6);
            m.rod(m.brace,clutch,new Vec3(x,20,seat.z),.55);
        }
        var corner=f.at("bridge_end");
        var mouth=f.at("mouth");
        // A continuous suspended guide above the moving cup, clear of
        // the cutting slot and the native bin at every height.
        var guide=corner.add(0,4,-2.3);
        m.bar(m.frame,guide,f.at("bridge_pickup").add(0,4,-2.3),.72,.72);
        m.bar(m.frame,guide,mouth.add(0,4,-2.3),.72,.72);
        m.rod(m.brace,mouth.add(0,4,-2.3),mouth.add(0,5.3,-2.3),.48);
        m.rod(m.brace,guide,new Vec3(guide.x,upper.y,upper.z),.29);
        if (carrier.z>=f.at("bridge_pickup").z)
            m.rod(m.shaft,carrier.add(0,2.3,-2.3),new Vec3(carrier.x,guide.y,carrier.z-2.3),.25);
    }

    void basket(Vec3 p,PassCargo.Rack rack,int side,double unload) {
        // The central 2.75-pixel passage stays vacant even with both bins
        // occupied. A low plinth carries the rear bin independently.
        var floor=p.add(0,-3.5,side*2.35);
        double gate=stroke(unload,0,.16,.83,1);
        for (int d:new int[]{-1,1}) {
            double length=3.35*(1-.96*gate);
            m.box(m.frame,floor.add(d*(3.35-length*.5),.16,0),length,.32,1.88);
            var post=floor.add(d*3.17,0,0);
            m.box(m.brace,post.add(0,1.28,0),.36,2.56,1.88);
            if (side<0 && p.z>=f.at("bridge_pickup").z)
                m.rod(m.shaft,post.add(0,2.5,0),floor.add(0,5.8,0),.16);
        }
        if (side>0 && !rack.empty())
            m.box(m.edge,floor.add(0,2.5,.8),6,.38,.24);
        m.box(m.shaft,floor.add(0,.58,.84),6.3,.52,.19);
        double height=1-during(unload,.16,.83);
        if (height>.001)
            rack.draw(f,floor.add(0,.32*height,0),5.88,1.44,1.73*height);
    }

    void pickup(@Nullable GantryPass.Target target,double u,PassCargo.Rack contents) {
        Vec3 crop=target==null?seat:PhysicalRoute.cell(target.at());
        // z-6.5 puts both the shoe and its linkage within the paid cell.
        double t=u<.52?during(u,0,.49):1-during(u,.55,1);
        double x=seat.x+(crop.x-seat.x)*during(t,0,.39);
        double z=seat.z-6.5*during(t,.39,.60);
        double y=21.375-15.375*during(t,.60,1);
        var p=new Vec3(x,y,z);
        var suspension=new Vec3(x,24.9,seat.z-6.5);
        var elbow=new Vec3(x,p.y+.97,suspension.z);
        double x0=f.at("first").x-3,x1=f.at("last").x+3;
        m.bar(m.frame,new Vec3(x0,24.9,suspension.z),new Vec3(x1,24.9,suspension.z),.84,.88);
        for (double stop:new double[]{x0,x1})
            m.bar(m.brace,new Vec3(stop,24.9,suspension.z),new Vec3(stop,20,seat.z),.65,.65);
        m.box(m.edge,suspension,2.4,1.32,1.66);
        m.rod(m.shaft,suspension,elbow,.33);
        m.rod(m.brace,elbow,p.add(0,.97,0),.22);
        m.box(m.shaft,p.add(0,.985,0),2.7,.40,2.33);
        String tool=target==null?"":target.tool();
        double close=stroke(u,.43,.52,.87,.97);
        boolean blade=tool.equals("cut") || tool.equals("replant");
        boolean drill=tool.equals("sow") || tool.equals("replant");
        boolean scoop=tool.equals("fruit") || tool.equals("pick");
        for (int d:new int[]{-1,1}) {
            var pin=p.add(d*1.19,.81,0);
            var toe=p.add(d*(1.19-.29*close),-1,0);
            m.rod(m.brace,pin,toe,.142);
            if (blade) {
                double scissor=stroke(u,.435,.515,.54,.62);
                m.box(m.edge,toe.add(-d*(.13+.32*scissor),-.06,d*.31),.26+.64*scissor,.19,.56);
            } else if (scoop) m.box(m.edge,toe.add(-d*.15,-.095,0),.53,.28,1.72);
        }
        if (drill && u>.37 && u<.56) {
            double travel=stroke(u,.37,.48,.515,.56);
            m.rod(m.edge,p.add(0,.8,-.99),p.add(0,.8-2.04*travel,-.99),.16);
        }
        if (!contents.empty()) {
            m.box(m.edge,p.add(0,-1,0),2.3,.18,1.57);
            contents.draw(f,p.add(0,-.91,0),1.42,1.50,1.54);
        }
    }
}
