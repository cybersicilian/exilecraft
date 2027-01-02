package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.world.phys.Vec3;

/** Treatments have a paid target at the station but no physical product.
 * Use the effect recorded with this stroke. Never infer a person or turn the
 * duration of a buff into a second machine clock. */
final class TreatmentTools {
    private TreatmentTools() {}

    static void work(WorkshopFrame f,HandCycle c,Goods g,Vec3 p,double depth) {
        double t=c.time(),d=f.size;
        var w=f.at("work");
        var floor=p.add(0,-d*.5,0);
        var mesh=f.m;
        var s=f.s;
        var receipt=f.view.data().getCompound(ProcessWork.JOB);
        int colour=switch (receipt.getString("effect")) {
            case "minecraft:fire_resistance" -> 0xffffa450;
            case "minecraft:night_vision" -> 0xff78d2df;
            case "minecraft:regeneration" -> 0xffef7ca4;
            case "minecraft:invisibility" -> 0xffb1badc;
            case "minecraft:slow_falling" -> 0xffdbe1ce;
            case "minecraft:strength" -> 0xfff3735e;
            case "minecraft:haste" -> 0xfff1cb71;
            default -> 0xffb2a2c3;
        };
        var accent=c.effect()?BodyMesh.light(colour):mesh.brace;
        switch (f.route.kind()) {
            case CINDER_BATH -> {
                int cups=min(g.units(),2);
                for (int i=0;i<cups;i++) {
                    double x=depth*((i+.5)/cups-.5);
                    double h=d*(.68-.54*c.work());
                    var pos=floor.add(x,h*.5,0);
                    f.place(WorkshopFrame.group(g,i,cups),pos,depth*.9/cups,h,depth*.76,0,0,c.work()>.32);
                }
                for (int sign:new int[]{-1,1}) {
                    var cup=w.add(sign*d*.26,-d*.26,0);
                    s.ring(mesh.edge,cup,X,Z,d*.244,.083,.22);
                    if (c.effect() && t>.24 && t<.715) {
                        var lobe=radial(X,Z,TAU*c.turns()+sign*PI*.5);
                        var pin=cup.add(lobe.scale(.22));
                        mesh.rod(mesh.shaft,cup.add(0,1.8,0),pin,.062);
                        mesh.rod(accent,pin,pin.add(lobe.scale(.15)),.066);
                    }
                }
            }
            case SOUL_CONDENSER -> {
                double h=d*(.72-.67*c.work());
                f.place(g,floor.add(0,h*.5,0),d*.55,h,depth*.55,0,0,false);
                for (int i=0;i<=1;i++) s.ring(mesh.edge,w.add(0,d*(i-.5),0),X,Z,d*.42,.14,.18);
                var end=f.at("release");
                var prev=w;
                int steps=s.detail?24:12;
                for (int i=1;i<=steps;i++) {
                    double u=i/(double)steps;
                    var ring=radial(X,Z,TAU*3*u).scale(.64*sin(u*PI));
                    var at=w.lerp(end,u).add(ring);
                    double advance=during(t,.27,.665);
                    boolean vapour=c.effect() && u<=advance && u>=advance-.20 && t<.705;
                    mesh.rod(vapour?accent:mesh.shaft,prev,at,.107);
                    prev=at;
                }
            }
            case DESCENT_RIG -> {
                double tight=stroke(t,.245,.336,.595,.725);
                double width=d*(.51+.43*tight);
                var skin=floor.add(0,d-.18,0);
                f.place(g,skin,width,.36,depth*.91,0,0,false);
                for (int i:new int[]{-1,1}) {
                    var clip=w.add(i*(width*.5+.086),d*.5-.2,0);
                    var slide=w.add(i*d*.68,-d*.4,0);
                    mesh.box(mesh.edge,clip,.17,.4,d*.94);
                    mesh.rod(mesh.shaft,slide,clip,.125);
                }
                if (c.effect() && t>.50 && t<.78) for (int i=-1;i<=1;i++) {
                    double down=during(t,.50,.78)*d*.78;
                    var point=w.add(i*d*.31,d*.4-down,0);
                    mesh.rod(accent,point,point.add(0,-.46,0),.066);
                }
            }
            case HORIZON_SCOPE -> {
                double height=d*(.76-.55*c.work());
                f.place(g,floor.add(0,height*.5,0),d*.89,height,depth*.86,0,0,false);
                var nose=f.at("grind");
                if (c.effect() && t>.23 && t<.68)
                    mesh.rod(mesh.shaft,nose,w.add(-d*.445,0,0),.34);
                var pivot=f.at("optics");
                double focus=stroke(t,.38,.55,.76,.945);
                for (int i=0;i<3;i++) {
                    var centre=pivot.add(0,0,(i-1)*(.84+.97*focus));
                    s.ring(mesh.edge,centre,X,Y,1.66-i*.25,.16,.34);
                    if (focus>.2) s.arc(accent,centre,X,Y,1.38-i*.25,.14,.19,
                            focus*PI+i*TAU/3,PI*.84,6);
                }
            }
            case VOID_ANCHOR -> {
                double height=f.limit("contact_height")-f.limit("deck_top");
                int count=min(4,g.units());
                for (int i=0;i<count;i++) {
                    var at=floor.add(((i%2)-.5)*d*.45,height*.5,((i/2)-.5)*depth*.49);
                    f.place(WorkshopFrame.group(g,i,count),at,d*.439,height,depth*.479,0,0,false);
                }
                BenchTools.jaws(f,w,d,.445,stroke(t,.195,.305,.716,.86));
                // Two dogs lock after the ram has seated, before it releases.
                double lock=stroke(t,.455,.505,.575,.635);
                for (int side:new int[]{-1,1})
                    mesh.box(mesh.edge,w.add(0,.3,side*(d*.55+1-lock)),d*.71,.31,.32);
            }
            case EMBER_CHIMNEY -> {
                double height=d*(.69-.58*c.work());
                f.place(g,floor.add(0,height*.5,0),d*.65,height,depth*.77,0,0,c.work()>.21);
                var exit=f.at("release");
                for (int i=1;i<=4;i++) {
                    var hinge=w.lerp(exit,i*.19);
                    double swing=stroke(t,.24+.066*i,.30+.066*i,.52+.06*i,.59+.06*i);
                    var lip=hinge.add(0,cos(swing*1.26)*1.53,-sin(swing*1.26)*1.53);
                    mesh.rod(mesh.edge,hinge.add(-.7,0,0),hinge.add(.7,0,0),.09);
                    mesh.rod(swing>.83?accent:mesh.shaft,hinge,lip,.16);
                }
            }
            case PRISM_VEIL -> {
                double h=d*(.4-.338*c.work());
                f.place(g,floor.add(0,h*.5,0),d*.83,h,depth*.85,0,0,false);
                double open=stroke(t,.34,.52,.78,.91);
                var axis=f.at("pivot");
                var throat=axis.add(0,-d*1.32,0);
                for (int i=0;i<3;i++) {
                    double angle=i*TAU/3+open*PI/3;
                    var ray=radial(X,Z,angle);
                    var tangent=radial(X,Z,angle+PI*.5);
                    var centre=throat.add(ray.scale(d*.54));
                    s.block(mesh.edge,centre,ray.scale(.68),Y.scale(.97),tangent.scale(1.58));
                    if (open>.82) {
                        mesh.rod(accent,axis,centre,.128);
                        mesh.rod(accent,centre,f.at("release"),.128);
                    }
                }
            }
            case STARFIRE_TEMPER -> {
                var origin=f.at("carrier");
                var at=floor.add(0,-.31,0);
                double h=f.limit("contact_height")-f.limit("deck_top");
                if (c.effect() && t<.27) {
                    var guide=origin.add(0,-.72,0);
                    mesh.rod(mesh.frame,guide,at.add(0,-.41,0),.26);
                }
                mesh.box(mesh.edge,c.effect() && t<.27?at:origin.add(0,-.31,0),d,.62,d);
                mesh.rod(mesh.shaft,origin.add(0,-.62,0),origin.add(0,-4.55,0),.78);
                f.place(g,floor.add(0,h*.5,0),d*.96,h,depth*.89,0,0,c.blow()>.75);
                if (c.effect() && c.blow()>.984)
                    s.ring(accent,origin.add(0,h,0),X,Z,d*.61,.135,.18);
            }
            default -> { }
        }
        if (!c.effect() || t<.64) return;
        // A single, short transfer at the machine's public applicator. The
        // effect target and the duration of the actual treatment stay private.
        var path=f.route.run("treatment");
        double progress=during(t,.64,.93);
        if (progress<1 && !c.quiet()) {
            double delta=min(.075,1.28/path.length());
            f.m.rod(accent,path.at(max(0,progress-delta)),path.at(progress),.123);
        }
        var a=f.at("applicator");
        double spread=stroke(t,.80,.925,.955,1);
        if (spread>0) {
            double r=.56+spread*1.63;
            switch(f.route.kind()) {
                case DESCENT_RIG,EMBER_CHIMNEY -> s.ring(accent,a.add(0,spread,0),X,Z,r,.14,.17);
                case VOID_ANCHOR -> {
                    for(int j=0;j<4;j++) s.arc(accent,a,X,Z,r,.27,.24,j*PI*.5,.91,4);
                }
                case PRISM_VEIL,HORIZON_SCOPE -> s.ring(accent,a,X,Y,r,.09,.27);
                default -> s.arc(accent,a,X,Y,r,.22,.18,PI*.25,PI*1.5,10);
            }
        }
    }
}
