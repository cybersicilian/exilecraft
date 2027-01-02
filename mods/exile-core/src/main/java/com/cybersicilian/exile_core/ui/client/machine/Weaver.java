package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import net.minecraft.world.phys.Vec3;

/** One revolution opens the shed, makes two opposing picks and takes up
 * their length. Without a successful pass the existing yarn stays on its beam. */
final class Weaver {
    private Weaver() {}
    static double pick(double t) {
        return WorkStroke.SCREEN.progress(t,.172,.798)*4;
    }
    static double shuttle(double t) {
        double q=pick(t)%2;
        return q<1?during(q,.19,.70):1-during(q,1.19,1.70);
    }

    static CarrierPose draw(WorkshopFrame f,double t) {
        var beam=f.at("inlet");
        var cloth=f.at("bin");
        double q=pick(t);
        double beat=q%1;
        double step=f.limit("travel_y");
        double raised=stroke(beat,.0,.16,.73,.89);
        double shed=q%2<1?raised:-raised;
        double take=floor(q)+during(beat,.815,1);
        double treadle=stroke(beat,.71,.82,.855,.974);
        double floor=f.limit("deck_top"),z=beam.z;
        var left=beam.add(0,1.78,0);
        var right=cloth.add(0,1.78,0);
        double width=f.limit("warp_width");
        // Both loaded drums clear the authored deck and turn only on take-up.
        for (var point:new Vec3[]{left,right}) {
            for(int side:new int[]{-1,1}) f.m.box(f.m.frame,point.add(0,-.89,side*width*.5),.51,1.78,.22);
            f.m.rod(f.m.shaft,point.add(0,0,-width*.5),point.add(0,0,width*.5),1);
            f.s.wheel(f.m.edge,point.add(0,0,-width*.5-.29),X,Y,1,.42,-take*PI*.5,0);
        }
        var cam=f.at("shaft");
        var rear=new Vec3(beam.x,floor+2.20,cam.z);
        var hub=rear.add(0,0,width*.35);
        f.m.rod(f.m.shaft,cam,rear,.29);
        f.m.rod(f.m.shaft,rear,hub,.25);
        f.s.wheel(f.m.edge,hub,X,Y,1.98,.44,PI*q,0);
        var crank=hub.add(radial(X,Y,PI*q).scale(1.41));
        var bar=new Vec3(beam.x,21+step*raised,z);
        f.m.rod(f.m.edge,crank,bar,.17);
        if (!f.view.bed().empty()) {
            var g=f.view.bed();
            var material=WorkStock.chip(g.sample(),f.s.light);
            if (material!=null) {
                double occupied=min(1,.3+g.units()/64.);
                f.m.rod(material,left.add(0,0,-width*.45*occupied),left.add(0,0,width*.45*occupied),1.17);
            } else f.article(g,left.add(0,2,0),1.9);
        }
        var yarn=f.input();
        if (t>0 && t<.845 && !yarn.empty()) {
            var thread=WorkStock.chip(yarn.sample(),f.s.light);
            if (thread!=null) {
                int ends=f.s.detail?clamp(yarn.units()*2,6,28):6;
                double breadth=cloth.x-beam.x;
                double progress=during(t,0,.17);
                double reedZ=10.05+treadle*.94;
                for (int i=0;i<ends;i++) {
                    double x=beam.x+(i+.5)*breadth/ends*progress;
                    boolean even=(i&1)==0;
                    double separation=(even?shed:-shed);
                    var dye=even?thread:thread.dim(.80);
                    var anchor=new Vec3(x,f.limit("warp_top"),z-width*.5);
                    var row=anchor.add(0,0,7.68);
                    var entry=new Vec3(x,15.14+max(0,separation)*3.53,11.07);
                    var selvage=new Vec3(x,entry.y,14.53);
                    var hem=new Vec3(x,f.limit("warp_top"),14.96);
                    double r=f.s.detail?.075:.132;
                    f.m.rod(dye,anchor,row,r);
                    f.m.rod(dye,row,entry,r);
                    f.m.rod(dye,entry,selvage,r);
                    f.m.rod(dye,selvage,hem,r);
                    if (f.s.detail) {
                        var eye=new Vec3(x,16.8+step*max(0,-separation),9.96);
                        f.m.rod(f.m.edge,eye,row,.052);
                        f.m.rod(f.m.shaft,new Vec3(x,13.62,reedZ),new Vec3(x,15.4,reedZ),.048);
                    }
                }
                // The weft tail is attached to the shuttle. It reaches the
                // opposite selvage before the reed moves.
                double slide=shuttle(t);
                var start=new Vec3(q%2<1?beam.x:cloth.x,17.28,12.8);
                var end=new Vec3(beam.x+31*slide,17.28,12.8);
                f.m.rod(thread,start,end,.089);
            } else {
                f.place(yarn,f.on("feed",during(t,.01,.4)).add(0,.24,0),3,.48,3,0,0,false);
            }
        }
        double out=during(t,.781,.97);
        LineMotion.table(f,t>0,(g,moving,i,n,lane)->{
            if (moving && t<.78) return;
            double pitch=width/n;
            double offset=pitch*(i-(n-1)*.5);
            var chip=WorkStock.chip(g.sample(),f.s.light);
            if (moving && out<.98) {
                var p=f.on("discharge",out);
                double length=max(.18,cloth.x-p.x);
                f.place(g,p.add(length*.5,.23,offset),length,.46,pitch*.9,0,0,false);
            } else if (chip!=null) {
                var c=right.add(0,0,offset);
                double radius=min(1.75,1.18+g.units()*.011);
                f.m.rod(chip,c.add(0,0,-pitch*.46),c.add(0,0,pitch*.46),radius);
            } else f.article(g,right.add(0,1.8,offset),min(1.35,pitch*.92));
        });
        return CarrierPose.turned(step*raised);
    }
}
