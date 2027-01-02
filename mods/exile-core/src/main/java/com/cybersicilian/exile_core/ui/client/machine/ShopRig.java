package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.world.phys.Vec3;

/** A common hollow spindle supports the paid metal. Each actual dispatch has
 * its own axial section. A lane is never interpreted as a physical outlet. */
final class ShopRig {
    private ShopRig() {}
    private enum Cut { ROLL, DRAW, THREAD, TURN, BORE, INDEX, FACE }
    static double advance(double t) {
        return WorkStroke.SCREEN.progress(t,.285,.59)*(1-during(t,.66,.87));
    }
    static double lift(double t) { return 1.92*(1-stroke(t,.236,.28,.595,.649)); }

    static CarrierPose draw(WorkshopFrame f,double t) {
        var m=f.m;
        var inlet=f.at("inlet");
        var work=f.at("work");
        double r=f.limit("bar_radius");
        double feed=during(t,.015,.238);
        double spin=WorkStroke.SCREEN.progress(t,.175,.629);
        double approach=TAU*spin*3;
        double cutter=f.at("cutter").x+advance(t)*f.limit("cutter_travel");
        if (!f.view.bed().empty()) {
            // Leave a clear shoulder at the entrance for the approaching bar.
            f.article(f.view.bed(),inlet.add(0,0,3.18),2.87);
        }
        int count=LineMotion.slots(f);
        if (t>0 && t<.645 && count>0) {
            double left=work.x-.25, right=f.at("release").x+2;
            double pitch=(right-left)/count;
            for (int i=0;i<count;i++) {
                var metal=LineMotion.input(f,i);
                if (metal.empty()) continue;
                var finish=WorkStock.chip(metal.sample(),f.s.light);
                var a=inlet.x+pitch*i;
                double x=a+feed*(left-inlet.x);
                double reach=min(x+pitch-.035,cutter);
                var origin=new Vec3(x,work.y,work.z);
                if (finish==null) {
                    // Square stock must fit the same circular bore at any turn.
                    f.place(metal,origin.add(pitch*.5,0,0),pitch-.035,r*1.36,r*1.36,0,toDegrees(approach),false);
                    continue;
                }
                var operation=select(f,i,t);
                double cut=clamp(reach-x,0,pitch-.035);
                if (t<.285) cut=0;
                if (t>=.59) cut=pitch-.035;
                if (i==0 && feed>0) {
                    // The tang always reaches back inside the stock chuck.
                    var tang=new Vec3(max(inlet.x,x-5.2),work.y,work.z);
                    m.rod(finish,tang,origin,r*.84);
                }
                if (cut>0) form(f,operation,origin,cut,finish,approach);
                if (pitch-.035>cut) m.rod(finish,origin.add(cut,0,0),origin.add(pitch-.035,0,0),r);
                if (f.s.detail) {
                    var tick=origin.add(pitch-.16,0,0);
                    var axis=radial(Y,Z,approach);
                    m.rod(finish.dim(.58),tick,tick.add(axis.scale(cut>=pitch-.16?r*.58:r)),.065);
                }
                if (cutter>=x && cutter<x+pitch && t>=.28 && t<.595) {
                    var tip=new Vec3(cutter,work.y+r,work.z);
                    engage(f,operation,tip,approach);
                }
            }
        }
        // Carry every actually unshipped lot once. Previous table contents
        // stay in their own rail pockets through a subsequent paid dispatch.
        double collect=during(t,.701,.785);
        double roll=WorkStroke.SCREEN.progress(t,.838,.991);
        var release=f.at("release");
        var elbow=f.at("handoff");
        var landed=f.at("landing");
        var claw=collect<.68?release.lerp(elbow,during(collect,0,.68)):
                elbow.lerp(landed,during(collect,.68,1));
        if (t>=.645 && t<.958 && !f.job.unshipped().isEmpty() && !f.view.bin().isEmpty()) {
            double open=.6*during(t,.785,.816);
            double gather=during(t,.645,.701);
            double seat=claw.y-r;
            double support=min(.125,seat-f.limit("rail_top"));
            if (support>.00001) {
                // The fingers share a telescoping floor. Stow the floor in
                // the receiving rail as its top reaches the rail's surface.
                double back=work.x-1.5+(release.x-work.x)*gather;
                double front=release.x+1.5;
                m.box(m.shaft,new Vec3((back+front)*.5,seat-support*.5,claw.z),
                        front-back,support,2.68);
            }
            if (t<.701) {
                // The cutoff carriage gathers the separate segments along
                // the spindle only after the traversing knife has withdrawn.
                var jaw=work.lerp(release,gather).add(-1.67,0,0);
                m.box(m.edge,jaw,.34,2.85,2.85);
                m.rod(m.shaft,work.add(-3,0,0),jaw,.23);
            }
            // Return above the tailstock before lowering the jaws again.
            double up=5*during(t,.816,.856);
            var top=claw.lerp(release,during(t,.856,.958)).add(0,2.03+up,0);
            var guide=new Vec3(top.x,release.y+7.5,top.z);
            m.rod(m.shaft,new Vec3(top.x,guide.y,release.z),guide,.18);
            m.rod(m.shaft,guide,top,.18);
            m.box(m.edge,top,3.08,.32,.34);
            for (int side:new int[]{-1,1}) {
                if (side<0 && gather<1) continue; // The gathering jaw closes this side.
                var end=top.add(side*(1.48+open),-1.99,0);
                m.rod(m.shaft,top.add(side*1.45,0,0),end,.135);
                m.box(m.edge,end.add(0,-.77,0),.18,1.54,2.75);
            }
        }
        LineMotion.table(f,t>0,(product,moving,i,n,dispatch)->{
            if (moving && t<.645) return;
            // The detached table does not specify one of the two rear bins.
            // Use the shared rail to the buffer. Only an addressed passage
            // may select the short branch.
            var dest=f.at("bin");
            var p=moving?claw:dest;
            if (moving && roll>0) {
                var turn=f.at("far_bin");
                var d=landed.distanceTo(turn);
                double bend=d/(d+turn.distanceTo(dest));
                p=roll<=bend?landed.lerp(turn,roll/bend):turn.lerp(dest,(roll-bend)/(1-bend));
            }
            double stripe=2.76/n;
            double off=stripe*(i+.5-n*.5);
            double h=shape(product)==Cut.ROLL?.64:1.68;
            if (moving && t<.701) {
                double phase=during(t,.645,.701);
                double start=work.x+(release.x-work.x)*(i+.5)/n;
                p=new Vec3(start,work.y,work.z).lerp(release,phase);
            }
            f.place(product,p.add(off,h*.5-r,0),stripe*.92,h,2.39,0,0,false);
        });
        return CarrierPose.turned(toDegrees(approach));
    }

    /** Classify the concrete result, including a recipe reaching a different
     * part than requested. A kit engages operations in its actual output order. */
    private static Cut shape(Goods out) {
        String name=HandMotion.form(out);
        if (name.contains("plate") || name.endsWith("_sheet")) return Cut.ROLL;
        if (name.contains("wire")) return Cut.DRAW;
        if (name.contains("screw") || name.contains("bolt")) return Cut.THREAD;
        if (name.contains("bearing") || name.contains("bushing")) return Cut.BORE;
        if (name.contains("gear") || name.contains("cogwheel")) return Cut.INDEX;
        if (name.contains("housing") || name.contains("casing")) return Cut.FACE;
        return Cut.TURN;
    }

    private static Cut select(WorkshopFrame f,int i,double time) {
        var lanes=f.view.stock().lanes();
        var all=lanes.isEmpty()?f.job.outputs():lanes.get(i).outputs();
        if (all.isEmpty()) return Cut.TURN;
        double t=advance(time)*LineMotion.slots(f)-i;
        return shape(all.get(clamp((int)(t*all.size()),0,all.size()-1)));
    }

    private static void form(WorkshopFrame f,Cut op,Vec3 a,double n,BodyMesh.Finish finish,double rotation) {
        var b=a.add(n,0,0);
        var m=f.m;
        switch (op) {
            case ROLL -> m.box(finish,a.lerp(b,.5),n,.73,2.71);
            case DRAW -> {
                for(int j=-1;j<=1;j++) m.rod(finish,a.add(0,0,j*.65),b.add(0,0,j*.65),.28);
            }
            case THREAD -> {
                m.rod(finish,a,b,.71);
                if (f.s.detail) {
                    int arcs=min(72,max(1,(int)ceil(6*n)));
                    var prev=a.add(radial(Y,Z,rotation).scale(.76));
                    for(int j=1;j<=arcs;j++) {
                        double q=j/(double)arcs;
                        var next=a.lerp(b,q).add(radial(Y,Z,rotation+TAU*q*n*.93).scale(.76));
                        m.rod(finish.dim(.72),prev,next,.095);
                        prev=next;
                    }
                }
            }
            case BORE,INDEX -> {
                var c=a.lerp(b,.5);
                f.s.ring(finish,c,Y,Z,1.03,.54,n);
                if (op==Cut.INDEX) for (int j=0;j<8;j++) {
                    var ray=radial(Y,Z,rotation+j*TAU/8);
                    f.s.block(finish,c.add(ray.scale(1.33)),X.scale(n*.5),ray.scale(.13),X.cross(ray).scale(.135));
                }
            }
            case FACE -> m.box(finish,a.lerp(b,.5),n,1.97,2.04);
            case TURN -> m.rod(finish,a,b,.96);
        }
    }

    private static void engage(WorkshopFrame f,Cut op,Vec3 p,double angle) {
        var m=f.m;
        switch (op) {
            case ROLL -> {
                for (int j:new int[]{-1,1}) {
                    var axle=p.add(-.7,-1.5+j*.94,0);
                    f.s.wheel(m.edge,axle,X,Y,.535,2.64,angle*j,0);
                }
            }
            case THREAD,DRAW -> f.s.ring(m.edge,p.add(-.21,-1.5,0),Y,Z,1.21,.36,.35);
            case BORE -> m.rod(m.edge,p.add(-.62,-1.5,0),p.add(.47,-1.5,0),.70);
            case INDEX -> f.s.wheel(m.edge,p.add(0,.29,0),X,Y,.32,.5,angle,8);
            case FACE -> m.rod(m.edge,p,p.add(0,-.52,0),.23);
            case TURN -> m.rod(m.edge,p,p.add(-.27,-.54,0),.125);
        }
    }
}
