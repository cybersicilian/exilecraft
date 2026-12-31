package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.SwitchJoints.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;

import com.cybersicilian.exile_core.multiblock.form.PanelStock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind;
import net.minecraft.util.FastColor;
import static java.lang.Math.*;

/** Interchangeable hardware on the same axle, gesture envelope and drive port.
 * The slide, drive mechanism and visible lamp lenses still belong to the era. */
final class PanelHardware {
    private PanelHardware() {}

    private static void stripe(WorldInk ink,double x,double y,double w,double h,double z,int colour) {
        ink.solid(x,y,w,h,z,colour|0xff000000,ink.print);
    }

    private static void roll(WorldInk ink,double x,double y,double w,double h,double z,int base) {
        stripe(ink,x,y,w,h*.13,z,shade(base,1.46));
        stripe(ink,x,y+h*.13,w,h*.08,z,shade(base,1.81));
        stripe(ink,x,y+h*.63,w,h*.19,z,shade(base,.75));
        stripe(ink,x,y+h*.82,w,h*.18,z,shade(base,.45));
    }

    /** Rails sit on the era-specific slide, below the moving arm. */
    static void guides(WorldInk ink,double axle) {
        if(ink.metal==null) return;
        int trim=alloy(ink);
        double z=ink.altitude(4.1);
        for(int sign:new int[]{-1,1}) {
            double x=axle+sign*12;
            switch(ink.metal) {
                case STEEL -> {
                    ink.mould.shoe(x-2,8,4,44,ink.altitude(3),z,iron(ink),trim);
                    for(int i=0;i<7;i++) stripe(ink,x-1.6,13+i*5.5,3.2,1.3,z+.08,trim);
                }
                case COBALT, DURATIUM -> {
                    ink.mould.shoe(x-2.7,7,5.4,46,ink.altitude(3),z,shade(trim,.32),trim);
                    stripe(ink,x-1,9,2,42,z+.1,trim);
                    if(ink.metal==PanelStock.DURATIUM) for(int i=0;i<8;i++)
                        stripe(ink,x-1.6,11.3+i*5,3.2,1.8,z+.2,shade(trim,1.48));
                }
                default -> {}
            }
        }
    }

    /** In switch coordinates. All caps end on the plane used by GripPlane. */
    static void handle(WorldInk ink,double x,double y,double travel) {

        double top=ink.altitude(travel),foot=ink.altitude(travel-3),mid=(foot+top)*.5;
        int trim=alloy(ink),steel=iron(ink),light=shade(trim,1.55);
        int dark=shade(steel,.42),edge=shade(steel,1.65);
        var m=ink.mould;
        if(ink.metal!=PanelStock.BRASS) ink.slab(x-26,y-4.6,52,10.5,foot-1,foot,0x140f0a,0x171316);
        switch(ink.metal) {
            case PRIMITIVE -> {
                m.shoe(x-26,y-4.6,52,9.2,foot,mid,0x864522,0xdf9750);
                roll(ink,x-24,y-3.9,48,7.8,mid+.1,0x9e592d);
                stripe(ink,x-19,y+1,35,.55,mid+.1,0x65321b);
                for(int sign:new int[]{-1,1}) {
                    m.shoe(x+sign*21-2,y-5,4,10,mid,top,steel,edge);
                    m.hex(x+sign*21,y,1.2,top,.72,top+.18,0xc49c69);
                }
            }
            case BRONZE -> {
                m.shoe(x-26,y-5.5,52,11,foot,mid,0x482219,trim);
                for(int i=-4;i<=4;i++) {
                    double a=x+3.5*i-1.53;
                    m.shoe(a,y-4.9,3.06,9.8,mid,top-.35,0x88402b,0xc97646);
                    roll(ink,a+.45,y-4.1,2.16,8.2,top-.28,0x9c4622);
                }
                for(int sign:new int[]{-1,1}) {
                    double at=x+sign*21;
                    m.shoe(at-4.6,y-7.4,9.2,14.8,mid,top,trim,light);
                    roll(ink,at-3.5,y-6.2,7,12.4,top+.04,trim);
                    m.hex(at,y,3.3,top,2.6,top+.1,dark);
                    m.hex(at,y,2.6,top+.1,0,top+.12,steel);
                    stripe(ink,at-1.7,y-.25,3.4,.5,top+.17,light);
                }
            }
            case STEEL -> {
                m.shoe(x-27,y-6.8,54,13.6,foot,mid,steel,trim);
                m.shoe(x-17,y-5.5,34,11,mid,top,0x252427,edge);
                for(int i=-4;i<=4;i++) {
                    double a=x+3.5*i-1.25;
                    stripe(ink,a,y-4.5,2.5,9,top+.1,0x45434a);
                    roll(ink,a,y-4.5,2.5,9,top+.14,0x595761);
                }
                for(int sign:new int[]{-1,1}) {
                    double at=x+sign*22;
                    stripe(ink,at-3.5,y-4.8,7,9.6,mid+.1,0xe5a13c);
                    ink.pivot(at,y,30);
                    stripe(ink,at-1.15,y-5,2.3,10,mid+.2,0x27211b);
                    ink.pop();
                    stripe(ink,at-3.5,y-4.8,7,.65,mid+.3,0xffce69);
                }
            }
            case COBALT, DURATIUM -> {
                boolean crystal=ink.metal==PanelStock.DURATIUM;
                int glow=ink.energized?light:trim;
                m.shoe(x-27,y-4,54,8,foot,mid,trim,light);
                for(int sign:new int[]{-1,1}) {
                    double at=x+sign*15;
                    m.shoe(at-10.5,y-6.4,21,12.8,mid,top,dark,trim);
                    roll(ink,at-9.2,y-5.1,18.4,10.2,top+.04,shade(trim,.39));
                    if(crystal) {
                        for(int i=0;i<3;i++) {
                            double a=at+sign*(i-1)*5;
                            stripe(ink,a-1.8,y-4,3.6,8,top+.1,0x0a1a20);
                            stripe(ink,a-1.25,y-3.45,2.5,6.9,top+.15,i==0?glow:trim);
                            stripe(ink,a-1.25,y-2.8,2.5,.9,top+.19,light);
                        }
                    } else {
                        for(int j:new int[]{-1,1}) {
                            double a=at+j*9.4;
                            ink.slab(a-.8,y-5.5,1.6,11,top,top+.14,dark,trim);
                            roll(ink,a-.8,y-5.5,1.6,11,top+.18,trim);
                        }
                        stripe(ink,at-8,y-1.35,16,2.7,top+.1,trim);
                        stripe(ink,at-7,y-.6,14,1.1,top+.16,glow);
                    }
                }
                if(crystal) {
                    m.hex(x,y,8.7,mid,7.2,top,light);
                    m.hex(x,y,7.2,top,4.7,top+.1,dark);
                    m.hex(x,y,4.7,top+.1,2.6,top+.25,trim);
                    m.hex(x,y,2.6,top+.25,0,top+.31,0xe3ffff);
                }
            }
            case BRASS -> ink.mounted(RackSprite.LEVER,x-GRIP_HALF,y-8,GRIP_HALF*2,16,travel);
        }
    }

    /** A paired lamp bank stays below the lens and clear of the grip at full throw. */
    static void pilots(WorldInk ink,double x,double y,double s) {
        if(ink.metal==null || ink.metal==PanelStock.PRIMITIVE || ink.metal==PanelStock.BRASS) return;
        int trim=alloy(ink),cast=iron(ink),dark=shade(cast,.48);
        var m=ink.mould;
        ink.push(x,y,s,s);
        if(ink.metal==PanelStock.STEEL || ink.metal==PanelStock.COBALT) {
            m.shoe(-10.8,-26.5,21.6,53,1.8,4,cast,trim);
            for(int i=-1;i<=1;i++) stripe(ink,-6,2.7*i-.7,12,1.4,4.2,dark);
        }
        for(int sign:new int[]{-1,1}) {
            double cy=sign*15.5;
            switch(ink.metal) {
                case BRONZE -> {
                    m.ring(0,cy,10.2,10.2,2,.85,5,trim);
                    m.ring(0,cy,8.67,8.67,5,.73,3,dark);
                }
                case STEEL -> m.shoe(-9,cy-9,18,18,4.05,6,dark,trim);
                case COBALT, DURATIUM -> {
                    m.hex(0,cy,11.8,2,10,5,trim);
                    m.hex(0,cy,10,5,0,5,dark);
                    if(ink.metal==PanelStock.DURATIUM)
                        m.hex(0,cy,13.8,1.9,12.7,3,shade(trim,1.42));
                }
                default -> {}
            }
        }
        ink.pop();
    }

    /** Preserve exact process readback and the warning colours on every scale. */
    static void gauge(WorldInk ink,double fraction,Kind kind) {
        if(ink.metal==null || !ink.close || ink.metal==PanelStock.BRASS || ink.metal==PanelStock.BRONZE) {
            PlateFrame.progress(ink,52,386,424,24,fraction,kind);
            return;
        }
        int trim=alloy(ink),cast=iron(ink);
        double filled=424*clamp(fraction,0,1);
        int signal=kind==Kind.WORKING?FastColor.ARGB32.lerp(.65f,ink.finish.light(),trim):MachineKit.colour(kind);
        if(ink.metal==PanelStock.PRIMITIVE) {
            ink.slab(52,386,424,24,3,6,cast,0x341e10);
            ink.slab(52,392,424,12,6,7,cast,0x120e09);
            ink.slab(52,394,filled,8,7,8,trim,signal);
            for(int i=1;i<8;i++) stripe(ink,51+i*53,386,2,6,7.2,trim);
            ink.mould.shoe(46+filled,383,12,30,8,12,trim,shade(trim,1.39));
            return;
        }
        int cells=switch(ink.metal) {
            case STEEL -> 10;
            case COBALT -> 20;
            case DURATIUM -> 40;
            default -> 1;
        };
        double pitch=424./cells,gap=ink.metal==PanelStock.STEEL?4:2;
        for(int i=0;i<cells;i++) {
            double x=52+i*pitch;
            double w=pitch-gap,n=w*clamp(filled/pitch-i,0,1);
            ink.slab(x,386,w,24,5,6.6,cast,shade(trim,.16));
            if(n>0) {
                stripe(ink,x,386,n,24,7,signal);
                roll(ink,x,386,n,24,7.12,signal);
            }
            if(ink.metal==PanelStock.DURATIUM)
                stripe(ink,x,397,w,2,7.22,cast);
        }
        stripe(ink,51.25+filled,384,1.5,28,7.5,shade(signal,1.56));
    }

    /** Both ends of the drive carry the same bearing or insulated socket. */
    static boolean coupling(WorldInk ink,boolean left) {
        if(ink.metal==null || ink.metal==PanelStock.BRASS) return false;
        int trim=alloy(ink),cast=iron(ink),edge=shade(trim,1.48);
        var m=ink.mould;
        ink.push(left?0:PlateFrame.W-68,0,1,1);
        double center=left?25:43;
        ConsoleFace.tube(ink,2,155,64,34,cast);
        switch(ink.metal) {
            case PRIMITIVE -> {
                m.shoe(center-9,144,18,56,2,15,0x7f4925,trim);
                for(int y:new int[]{153,191}) CornerPlate.bolt(ink,center,y,6,15,2,0x999488);
            }
            case BRONZE -> {
                m.shoe(center-17,130,34,84,2,14,cast,trim);
                for(int i=0;i<5;i++) m.shoe(center-19,136+15*i,38,12,14,19,trim,edge);
            }
            case STEEL -> {
                m.shoe(center-20,116,40,126,2,17,cast,trim);
                for(int i=0;i<5;i++) m.shoe(center-17,144+14*i,34,8,17,20,trim,edge);
                for(int y:new int[]{130,228}) CornerPlate.bolt(ink,center,y,8,17,3,trim);
            }
            case COBALT, DURATIUM -> {
                m.shoe(center-21,114,42,143,2,16,shade(cast,.5),trim);
                int n=ink.metal==PanelStock.COBALT?3:5;
                for(int i=0;i<n;i++) {
                    double cy=130+i*110./(n-1);
                    m.hex(center,cy,n==5?12:17,16,n==5?10:14,20,trim);
                    m.hex(center,cy,n==5?10:14,20,n==5?6:9,20.4,cast);
                    m.hex(center,cy,n==5?6:9,20.4,0,21,edge);
                }
            }
            default -> {}
        }
        ink.pop();
        return true;
    }
}
