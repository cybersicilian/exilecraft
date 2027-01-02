package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.world.phys.Vec3;

/** Contacts measured from the moving floor of each occupied parcel. The
 * historical drum, wedge, fan and screen remain the full-sized carriers. */
final class BenchTools {
    private BenchTools() {}
    static void work(WorkshopFrame f,HandCycle c,Goods input,Vec3 centre,double depth) {
        var rest=f.at("work");
        double span=f.size;
        var base=centre.add(0,-span*.5,0);
        double t=c.time();
        double progress=c.work();
        String shape=HandMotion.form(input);
        if (f.s.detail && (c.paid() || c.shaft()>0)) {
            var p=f.at("pivot");
            // A partial shaft turn is a fixed eccentric, with no powered tool contact.
            var pin=radial(X,Y,TAU*c.shaft());
            if (f.route.kind()==PhysicalRoute.Kind.ESCAPEMENT_MILL) p=f.at("spindle");
            double radius=min(1.2,span*.39);
            f.m.rod(f.m.shaft,p,p.add(0,0,radius*.5),radius*.46);
            f.m.bar(f.m.edge,p.add(0,0,radius*.5),p.add(pin.scale(radius)).add(0,0,radius*.5),radius*.32,radius*.26);
        }
        switch (f.route.kind()) {
            case GLAZING_LEHR -> {
                // A populated, slotted rack. Pitch is fixed by the occupied
                // width. On heating the slots close as the charge consolidates.
                boolean slotted=shape.endsWith("_pane");
                int panes=min(f.s.detail?(slotted?16:3):2,input.units());
                double heat=during(t,.31,.565);
                double step=depth/max(1,panes);
                for (int i=0;i<panes;i++) {
                    double h=span*(slotted?.97-.29*heat:.79-.075*heat);
                    double z=(i+.5-panes*.5)*step*(1-.13*heat);
                    f.place(WorkshopFrame.group(input,i,panes),base.add(0,h*.5,z),
                            span*.91,h,step*(slotted?.51+.35*heat:.84),0,0,heat>.22);
                }
                rollers(f,c,rest,span,3);
                if (heat>0 && t<.88) {
                    var ceramic=f.m.brace.lit(t<.55?0xffffad5a:0xffd88447);
                    for (int side:new int[]{-1,1}) f.m.box(ceramic,rest.add(0,0,side*span*.536),span,.27,.16);
                }
            }
            case PULP_BEATER -> {
                boolean recycling=shape.equals("paper") || shape.equals("book");
                int stems=min(input.units(),f.s.detail?6:2);
                double tear=during(t,.26,.47),press=during(t,.46,.61);
                double pitch=depth/max(stems,1);
                for (int i=0;i<stems;i++) {
                    double z=(i+.5-stems*.5)*pitch;
                    double h=span*(.68-.43*tear-.16*press-(recycling?.29*(1-tear):0));
                    double lift=span*.26*tear*(1-press);
                    double width=span*(.36+.61*tear+(recycling?.47*(1-tear):0));
                    var foot=base.add(0,lift,z);
                    f.place(WorkshopFrame.group(input,i,stems),foot.add(0,h/2,0),width,h,pitch*.84,0,0,false);
                    if (tear>0 && f.s.detail) f.m.rod(f.m.edge,foot.add(-width*.5,0,0),
                            foot.add(width*.5,0,0),.033);
                }
                // The screen is under the fibres and folds flat for the press.
                if (c.paid() && t>.265 && t<.74) {
                    var foot=rest.add(0,-span*.5+span*.26*tear*(1-press),0);
                    f.m.box(f.m.shaft,foot.add(0,-.07,0),span,.14,span);
                    double y=span*(.68-.43*tear-.16*press)+1.45*(1-stroke(t,.395,.55,.615,.73));
                    f.m.box(f.m.edge,foot.add(0,y+.12,0),span,.24,span);
                }
                rollers(f,c,rest,span,2);
            }
            case BALLAST_BREAKER -> {
                // Lift and free fall inside the lip. The drop resets at zero
                // height, not at the top of the next revolution.
                int groups=min(3,input.units());
                double step=depth/max(1,groups);
                for (int i=0;i<groups;i++) {
                    double u=(progress*3+i/3.)%1;
                    double rise=(u<.64?ease(u/.64):1-pow((u-.64)/.36,2))*sin(PI*progress);
                    double size=span*(.57-.28*progress);
                    var p=base.add(0,span*.39*rise+size*.5,(i+.5-groups*.5)*step);
                    f.place(WorkshopFrame.group(input,i,groups),p,size,size,step*.84,0,0,false);
                    if (rise>0 && u<.64) f.m.box(f.m.edge,p.add(0,-size*.5-.04,0),size,.08,step*.90);
                }
                if (c.paid()) for (int i=-1;i<=1;i++)
                    f.m.box(f.m.shaft,rest.add(0,-span*.5-.07,i*span*.32),span,.14,span*.13);
            }
            case QUARTZ_SPLITTER -> {
                double h=f.limit("contact_height")-f.limit("deck_top");
                f.place(input,base.add(0,h*.5,0),span*.88,h,depth*.84,0,0,false);
                double lock=stroke(t,.21,.31,.705,.79);
                jaws(f,rest,span,.44,lock);
                if (!input.empty() && c.press()>.96) {
                    var top=base.add(0,h,depth*.425);
                    f.m.bar(f.m.frame,top,top.add(.08,-h*.56,0),.06,.044);
                    f.m.bar(f.m.frame,top.add(.08,-h*.56,0),top.add(-.18,-h,0),.06,.044);
                }
            }
            case SOUL_WINNOWER -> {
                // The opening and all the carried soil share the same signed
                // screen displacement. The grains are already at rest at release.
                int pieces=min(input.units(),3);
                double step=depth/max(pieces,1);
                for (int i=0;i<pieces;i++) {
                    double h=span*(.45-.24*progress);
                    var p=base.add(span*.14*(i-1),h*.5,(i+.5-pieces*.5)*step);
                    f.place(WorkshopFrame.group(input,i,pieces),p,span*.61,h,step*.90,0,0,false);
                    double drift=sin(PI*progress);
                    if (drift>0 && f.s.detail)
                        f.m.rod(f.m.brace,p.add(0,h*.5,0),p.add(drift*.4,h*.5+.8*drift,0),.043);
                }
            }
            case RELAY_STRIPPER -> {
                int pieces=min(input.units(),2);
                double split=during(t,.37,.57);
                double step=depth/max(1,pieces);
                for (int i=0;i<pieces;i++) {
                    double h=span*(.38-.17*split);
                    var p=base.add(0,h*.5,(i+.5-pieces*.5)*step);
                    f.place(WorkshopFrame.group(input,i,pieces),p,span*.86,h,step*.82,0,0,false);
                }
                jaws(f,rest.add(0,-span*.27,0),span,.43,stroke(t,.22,.3,.62,.74));
                var underside=rest.add(0,span*(.38-.17*split-.5)+1.65*(1-stroke(t,.30,.395,.53,.68)),0);
                f.m.box(f.m.shaft,underside.add(0,.24,0),.66,.48,span*.82);
                f.m.rod(f.m.edge,underside.add(0,.48,0),rest.add(0,2.6,0),.17);
            }
            case CHARGE_RETORT -> {
                double slide=stroke(t,.24,.32,.62,.73);
                double shrink=during(t,.34,.62);
                int cups=min(3,input.units());
                double pitch=depth/max(cups,1);
                for (int i=0;i<cups;i++) {
                    double h=span*(.59-.38*shrink);
                    var p=base.add(0,h*.5,(i+.5-cups*.5)*pitch);
                    f.place(WorkshopFrame.group(input,i,cups),p,span*.72,h,pitch*.88,0,0,shrink>.18);
                }
                for (int i:new int[]{-1,1}) {
                    var cap=rest.add(i*span*(.56+.31*(1-slide)),0,0);
                    f.m.box(f.m.frame,cap,span*.11,span*.85,span*.86);
                    if (slide>.97) f.s.arc(f.m.edge.lit(0xffe87d31),cap,Y,Z,span*.31,.17,.44,TAU*c.turns(),2.7,6);
                }
            }
            case PEARL_RECOVERY -> {
                double w=span*(.82-.29*progress);
                // A split extraction collar contracts with the paid eye.
                double side=w/(abs(cos(TAU*progress))+abs(sin(TAU*progress)));
                f.place(input,base.add(0,w*.5,0),side,w,min(depth*.8,side),360*progress,0,false);
                if (c.feed()>=1 && t<.74) {
                    var p=rest.add(0,(w-span)*.5,0);
                    for (int sign:new int[]{-1,1}) f.s.arc(f.m.edge,p,X,Y,w*.52,.13,.18,
                            sign*PI*.5-1.12+progress*PI,2.24,8);
                }
            }
            case VACUUM_FREEZER -> {
                double piston=stroke(t,.32,.565,.635,.739);
                double h=span*(.92-.18*piston);
                boolean liquid=shape.endsWith("_bucket");
                int blocks=min(4,input.units());
                if (liquid) {
                    // The returned vessel belongs to the paid output. Tilt the
                    // full bucket here without fabricating a second empty one.
                    double tip=during(t,.25,.43);
                    f.place(input,pivotBucket(base,span,depth,tip),span*.56,span*.58,depth*.57,0,75*tip,false);
                    blocks=0;
                }
                for (int i=0;i<blocks;i++) {
                    var p=base.add(span*((i%2)*.5-.25),h*.5,depth*((i/2)*.5-.25));
                    f.place(WorkshopFrame.group(input,i,blocks),p,span*(.4+.099*piston),h,
                            depth*(.4+.099*piston),0,0,false);
                }
                var contact=rest.add(0,-span*.5+h+.205+span*.42*(1-piston),0);
                f.m.box(f.m.shaft,contact,span,.41,span);
                f.m.rod(f.m.edge,contact.add(0,.205,0),rest.add(0,span*1.38,0),.25);
                if (piston>0) f.m.box(f.m.brace.tint(0xffb0deec),contact.add(0,0,span*.505),span*piston,.19,.06);
            }
            case ESCAPEMENT_MILL,STORM_GROUND -> HighWorks.work(f,c,input,base,depth);
            default -> { }
        }
    }

    private static Vec3 pivotBucket(Vec3 base,double span,double depth,double tilt) {
        double angle=toRadians(75*tilt);
        return base.add(0,span*.29*cos(angle)+depth*.285*sin(angle),0);
    }

    static void jaws(WorkshopFrame f,Vec3 p,double width,double radius,double closed) {
        double jaw=width*.145;
        for (int sign:new int[]{-1,1}) {
            double x=sign*(width*radius+jaw*.5+width*.31*(1-closed));
            f.m.box(f.m.shaft,p.add(x,0,0),jaw,width*.49,width*.78);
            f.m.box(f.m.edge,p.add(x,-width*.27,0),jaw*1.22,width*.12,width*.87);
        }
    }

    private static void rollers(WorkshopFrame f,HandCycle c,Vec3 work,double span,int n) {
        if (!f.s.detail) return;
        double r=span*.112;
        for (int i=0;i<n;i++) {
            var p=work.add((i-(n-1)*.5)*span*.73,-span*.5-r,0);
            f.m.rod(f.m.shaft,p.add(0,0,-span*.48),p.add(0,0,span*.48),r);
            f.s.wheel(f.m.edge,p.add(0,0,span*.52),X,Y,r,.09,-TAU*c.turns(),0);
        }
    }

    /** A cup held on two telescoping slides follows the actual dogleg. */
    static void unload(WorkshopFrame f,HandCycle c,Vec3 p) {
        if (f.route.kind()!=PhysicalRoute.Kind.PEARL_RECOVERY || c.release()<=0) return;
        var foot=p.add(0,-f.size*.5,0);
        var lift=f.at("bin").add(0,-f.size*.5-.25,0);
        var hinge=new Vec3(lift.x,foot.y-.25,lift.z);
        f.m.rod(f.m.frame,lift,hinge,.19);
        f.m.rod(f.m.shaft,hinge,new Vec3(lift.x,hinge.y,foot.z),.17);
        f.m.rod(f.m.shaft,new Vec3(lift.x,hinge.y,foot.z),foot.add(0,-.25,0),.16);
        f.m.box(f.m.edge,foot.add(0,-.105,0),f.size,.21,f.size);
        for (int side:new int[]{-1,1}) f.m.box(f.m.shaft,foot.add(0,.29,side*f.size*.48),f.size,.58,.12);
    }
}
