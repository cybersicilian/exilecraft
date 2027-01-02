package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.world.phys.Vec3;

/** Star-sized hand machines. Contact faces are authored in controller
 * pixels, not in the scaled coordinate system of the upper mechanism. */
final class HighWorks {
    private HighWorks() {}

    static void work(WorkshopFrame f,HandCycle c,Goods charge,Vec3 base,double depth) {
        if (f.route.kind()==PhysicalRoute.Kind.STORM_GROUND) wires(f,c,charge,base,depth);
        else mill(f,c,charge,base,depth);
    }

    private static void mill(WorkshopFrame f,HandCycle c,Goods charge,Vec3 base,double depth) {
        var at=f.at("work");
        var post=f.at("spindle");
        double unit=f.size/16;
        double t=c.escapement();
        double angle=TAU*t;
        var axle=at.add(0,unit*2,unit*8.2);
        var latch=axle.add(unit*5,unit*5,0);
        // This is an escapement, not a rotating dial driven by wall time.
        f.s.wheel(f.m.shaft,axle,X,Y,unit*4.5,unit*.9,-angle,8);
        double pull=unit*1.8*pow(sin(8*PI*t),2);
        f.m.bar(f.m.edge,latch,latch.add(-unit*2.4,-unit*2.3+pull,0),unit*.69,unit*.62);
        if (f.s.detail) {
            var elbow=new Vec3(axle.x,post.y,axle.z);
            f.m.rod(f.m.frame,post,elbow,unit*.72);
            f.m.rod(f.m.shaft,elbow,axle,unit*.6);
        }
        // Side-by-side millstones close over a measured row at the nip.
        double nip=stroke(c.time(),.26,.405,.615,.73);
        for (int k=-1;k<=1;k+=2) {
            var center=at.add(k*unit*(3.83+2*(1-nip)),0,0);
            f.s.wheel(f.m.edge,center,X,Y,unit*3,unit*12,k*angle*2,0);
        }
        int n=min(charge.units(),f.s.detail?16:4);
        double step=depth*.9/max(1,min(4,n));
        double h=unit*(3.2-1.64*nip);
        for (int i=0;i<n;i++) {
            var p=base.add(0,(i/4+.5)*h,(i%4-(min(4,n)-1)*.5)*step);
            f.place(WorkshopFrame.group(charge,i,n),p,unit*(3-1.76*nip),h,step*.9,0,0,false);
        }
        if (f.s.detail && c.paid()) {
            double sift=unit*.58*c.shake(6);
            for (int i=-2;i<=2;i++) f.m.box(f.m.shaft,at.add(unit*11+sift,-unit*8.3,i*unit*2.7),
                    unit*5,unit*.55,unit*.58);
        }
    }

    private static void wires(WorkshopFrame f,HandCycle c,Goods wire,Vec3 base,double depth) {
        var work=f.at("work");
        double unit=f.size/16;
        double closed=stroke(c.time(),.28,.39,.60,.71);
        var spool=f.at("inlet").add(0,0,unit*8.8);
        double spin=TAU*3*c.feed();
        var form=HandMotion.form(c.paid()?f.input():f.view.bed());
        boolean tension=form.endsWith("_wire") || form.endsWith("_coil");
        f.s.wheel(f.m.shaft,spool,X,Y,unit*6.8,unit*1.15,tension?-spin:0,0);
        for (int sign:new int[]{-1,1}) {
            var centre=work.add(-unit*12,sign*unit*11.21,0);
            f.s.wheel(f.m.edge,centre,X,Y,unit*3,unit*1.7,tension?sign*spin*2:0,0);
            var clamp=work.add(sign*unit*(7.75+3*(1-closed)),0,0);
            f.m.box(f.m.shaft,clamp,unit*1.1,unit*16,unit*14);
        }
        int cols=min(tension?(f.s.detail?8:4):3,wire.units());
        int groups=min(wire.units(),cols*(f.s.detail?6:2));
        double pitch=depth*.88/max(1,cols);
        double height=f.size/max(1,(int)ceil(groups/(double)max(1,cols)));
        for (int i=0;i<groups;i++) {
            var p=base.add(0,(i/cols+.5)*height,(i%cols-(cols-1)*.5)*pitch);
            f.place(WorkshopFrame.group(wire,i,groups),p,tension?unit*14.4:unit*11,height,pitch*.84,0,0,false);
        }
        // The arrester remains twenty pixels above the top of the winding.
        // No arc without a real load and both closed shunts.
        if (!wire.empty() && closed>.999 && c.time()>=.40 && c.time()<=.598 && c.paid()) {
            var foot=work.add(0,f.size*.5,0);
            var tip=work.add(0,f.limit("contact_height")-work.y,0);
            if (abs(tip.y-foot.y-f.limit("electrode_gap"))<.01) {
                int segments=f.s.detail?7:3;
                var last=tip;
                for (int i=1;i<=segments;i++) {
                    double q=i/(double)segments;
                    double bend=c.quiet()?0:sin(PI*q)*sin(5*i+TAU*c.work())*unit*1.85;
                    var here=tip.lerp(foot,q).add(bend,0,0);
                    f.m.rod(BodyMesh.light(0xffa8dbff),last,here,unit*.24);
                    last=here;
                }
            }
        }
        if (c.paid() && c.release()>0 && c.release()<1) {
            var brush=f.on("discharge",c.release()).add(-unit*7.7,-unit*3,0);
            f.m.box(f.m.frame,brush,unit*.95,unit*10,unit*15);
            f.m.rod(f.m.shaft,brush.add(0,unit*5,0),work.add(0,unit*8,-unit*10),unit*.44);
        }
    }
}
