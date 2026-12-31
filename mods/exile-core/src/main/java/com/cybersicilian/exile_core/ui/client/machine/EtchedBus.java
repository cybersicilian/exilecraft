package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.ConsoleOutline.*;
import static com.cybersicilian.exile_core.ui.client.machine.DisplayCircuit.path;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Plane;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.multiblock.form.PanelStock;
import net.minecraft.util.FastColor;

/** Recessed copper on the common face. Each neighbour owns its half of a trace.
 * The shared pins have fixed pitch regardless of the device and its grade. */
final class EtchedBus {
    private EtchedBus() {}

    private static final double PIN=-11;
    private static final double[] ROW={129,148,225,244};

    private static double x(int side,double local) { return side>0?local:W-local; }

    // Copper foil surrounds a plated drill. The dark bore stays legible without glow.
    private static void via(WorldInk ink,double x,double y,int metal,double r) {
        var m=ink.mould;
        m.hex(x,y,r+1.7,1.82,r,1.96,0x160f0b);
        m.hex(x,y,r,1.96,r*.52,2.23,metal);
        m.hex(x,y,r*.52,2.23,r*.38,2.05,shade(metal,1.38));
        m.hex(x,y,r*.38,2.05,0,2.05,0x100c08);
    }

    private static int copper(WorldInk ink) {
        return FastColor.ARGB32.lerp(.32f,0xc47b42,alloy(ink));
    }

    private static int fingers(WorldInk ink) {
        return ink.metal==null?2:ink.metal.contacts();
    }

    private static double width(WorldInk ink,int i) {
        boolean supply=i==0 || i==3;
        return switch(stock(ink)) {
            case PRIMITIVE -> supply?9:6;
            case BRASS, BRONZE -> supply?6:4;
            case STEEL -> supply?5:3.5;
            case COBALT, DURATIUM -> supply?4.5:3;
        };
    }

    private static PanelStock stock(WorldInk ink) {
        return ink.metal==null?PanelStock.BRASS:ink.metal;
    }

    /** Both sides of a chip meet flush. The contacts echo the grade marks on the item. */
    private static void contacts(WorldInk ink,double cx,double cy,int metal,int side) {
        int count=fingers(ink);
        if(stock(ink)==PanelStock.PRIMITIVE) {
            ink.slab(side>0?cx-11:cx-(X-24),cy-4,X-13,8,1.5,2.7,0x3d251b,metal);
            CornerPlate.bolt(ink,cx,cy,9,2.7,2,0xbdb39b);
            return;
        }
        for(int i=0;i<count;i++) {
            double y=cy+8*(i-(count-1)*.5);
            ink.solid(cx-11,y-2.5,22,5,1.84,0xff000000|metal,ink.light);
            ink.solid(cx-10,y-2,20,1.3,1.91,shade(metal,1.38),ink.print);
        }
        double start=side==1?cx+11:cx-11-(X-35);
        double w=X-35,center=start+w*.5;
        var m=ink.mould;
        switch(stock(ink)) {
            case BRASS -> {
                ink.slab(start,cy-14,w,28,1.5,4,0x40281b,shade(metal,.69));
                CornerPlate.bolt(ink,center,cy,7,4,1.5,metal);
            }
            case BRONZE -> {
                ink.slab(start,cy-22,w,44,1.5,3.8,0x200e0b,0x55281e);
                for(int i=-2;i<=2;i++)
                    ink.slab(start,cy+i*8-2,w,5,3.9,5,0x542014,shade(metal,1.27));
            }
            case STEEL, COBALT, DURATIUM -> {
                ink.slab(start,cy-29,w,58,1.31,3.1,0x100e0b,0x211e1e);
                ink.solid(start,cy-29,w,3,3.21,shade(metal,1.22),ink.print);
                ink.solid(start,cy+26,w,3,3.21,shade(metal,.74),ink.light);
                if(stock(ink)==PanelStock.STEEL) {
                    for(int i=-1;i<=1;i++) ink.slab(start,cy+i*12-3,w,6,3.3,5,iron(ink),metal);
                } else {
                    m.shoe(center-5,cy-19,10,38,3.2,5,iron(ink),metal);
                    int steps=stock(ink)==PanelStock.COBALT?2:4;
                    for(int i=0;i<steps;i++)
                        ink.solid(center-2.8,cy+11-i*9,5.6,5,5.1,shade(metal,1.4),ink.print);
                }
            }
            default -> {}
        }
    }

    static void draw(WorldInk ink,Era era) {
        int metal=alloy(ink),cu=copper(ink);
        boolean lit=ink.energized && era==Era.STAR;
        for(int side:new int[]{1,-1}) {
            boolean joined=ink.joins(side==1?LEFT:RIGHT);
            if(joined) {
                double at=x(side,PIN);
                for(int i=0;i<ROW.length;i++) {
                    boolean live=lit && i==1;
                    path(ink,side,live?ink.finish.light():cu,width(ink,i),live,-X,ROW[i],PIN,ROW[i]);
                    via(ink,at,ROW[i],metal,i%3==0?8:6);
                }
                if(stock(ink)==PanelStock.PRIMITIVE) {
                    for(int i:new int[]{0,3}) CornerPlate.bolt(ink,at,ROW[i],9,2.3,1.8,metal);
                } else {
                    // A short fan-out to a bank of solder fingers, away from the bezel.
                    if(!ink.joins(TOP))
                        path(ink,side,cu,4,false,PIN,ROW[0],PIN,101,-15,97,-15,68-4*(fingers(ink)-1));
                    contacts(ink,x(side,-24),68,metal,-side);
                    path(ink,side,cu,4,false,PIN,ROW[3],PIN,271,-32,292,-32,308);
                    via(ink,x(side,-32),308,metal,7);
                }
            }
            if(ink.joins(TOP)) riser(ink,side,true,joined,cu,metal);
            if(ink.joins(BOTTOM)) riser(ink,side,false,joined,cu,metal);
        }
    }

    /** Exit through the clear corners of the instrument. Even the tall pair of
     * gauge seats stops short of the two contact banks beside the name plates. */
    private static void riser(WorldInk ink,int side,boolean top,boolean joined,int cu,int metal) {
        double edge=top?-Y:H+Y;
        int dir=top?1:-1;
        for(int i=0;i<3;i++) {
            double pin=112+17*i;
            double bend=edge+dir*(13+7*i);
            double y=edge+dir*65;
            double end=pin-dir*36;
            path(ink,side,cu,width(ink,i),false,pin,edge,pin,bend,end,bend+dir*36,end,y);
            via(ink,x(side,end),y,metal,6.5);
        }
        double y=edge+dir*65;
        double tap=edge+dir*33;
        path(ink,side,cu,4,false,146-dir*36,y,202,y,234,tap,264,tap);
        if(side==1) {
            ink.pivot(264,edge,90);
            contacts(ink,264+dir*(X-24),edge,metal,-dir);
            ink.pop();
        }
        if(joined) {
            path(ink,side,cu,4.5,false,112-dir*36,y,31,y,PIN,y+dir*(31-PIN),PIN,top?ROW[0]:ROW[3]);
        }
    }

    /** Each copper run widens into a tinned pad just under the fitting's lip. */
    private static void terminal(WorldInk ink,int side,double edge,double y) {
        double left=x(side,edge)-10;
        int metal=alloy(ink);
        ink.slab(left,y-5,20,10,1.73,1.91,0x130f0c,0x231b14);
        ink.slab(left+1,y-3.6,18,7.2,1.92,2.45,shade(metal,.52),metal);
        ink.solid(left+2,y-3,16,1.8,2.5,shade(metal,1.54),ink.print);
    }

    static void drive(WorldInk ink) {
        for(int side:new int[]{1,-1}) {
            if(ink.joins(side==1?LEFT:RIGHT)) {
                // The flanges sit behind the two ends of the pipe clamp.
                double left=side==1?12:W-40;
                ink.mould.shoe(left,117,28,139,1.8,3.5,0x150f0b,iron(ink));
            }
        }
        leads(ink,12,12);
        bottomFeed(ink,428);
    }

    // The outer two plated holes register with the bottom edge of the last instrument.
    private static void bottomFeed(WorldInk ink,double edge) {
        if(!ink.joins(BOTTOM)) return;
        for(int side:new int[]{1,-1}) {
            double at=x(side,182);
            path(ink,side,copper(ink),5,false,182,H+Y-65,182,edge);
            ink.pivot(at,edge,-90);
            terminal(ink,1,at,edge);
            ink.pop();
        }
    }

    private static void bridge(WorldInk ink,double lip,double y) {
        path(ink,1,copper(ink),4,false,lip,y,W-lip,y);
        terminal(ink,1,lip,y);
        terminal(ink,-1,lip,y);
    }

    static void dials(WorldInk ink,Area first,Area last,double width) {
        leads(ink,first.cx()-width*.5,last.cx()-width*.5);
        if(first.cx()<W*.5) bridge(ink,first.cx()+width*.5,first.cy());
        bottomFeed(ink,last.bottom()+2.5);
    }

    static void stock(WorldInk ink,Area input) {
        leads(ink,input.x(),input.x());
        for(int sign:new int[]{-1,1}) bridge(ink,input.end(),input.cy()+sign*10);
        bottomFeed(ink,434);
    }

    private static void leads(WorldInk ink,double topX,double bottomX) {
        for(int side:new int[]{1,-1}) {
            if(!ink.joins(side==1?LEFT:RIGHT)) continue;
            for(int i=0;i<ROW.length;i++) {
                double y=ROW[i],edge=i<2?topX:bottomX;
                path(ink,side,copper(ink),width(ink,i),false,PIN,y,edge,y);
                terminal(ink,side,edge,y);
            }
        }
    }

    /** Run to the stationary slide and lamp sockets, clear of the moving grip. */
    static void lever(WorldInk ink,Plane p,boolean left,boolean right) {
        double x=p.tile().cx(),y=p.tile().cy(),scale=p.scale();
        int cu=copper(ink),metal=alloy(ink);
        if(ink.joins(TOP)) {
            if(left && !ink.joins(LEFT)) fromAbove(ink,1,27,cu);
            if(right && !ink.joins(RIGHT)) fromAbove(ink,-1,22,cu);
        }
        double axle=x+(SwitchJoints.GRIP_X-50)*scale;
        if(left) {
            double socket=axle-15*scale;
            double start=ink.joins(LEFT)?PIN:27;
            boolean room=socket-start>133;
            if(room && stock(ink)!=PanelStock.PRIMITIVE && stock(ink)!=PanelStock.BRASS)
                relay(ink,start,socket,y,metal,cu);
            else for(int i=0;i<ROW.length;i++) {
                double a=ROW[i],b=y+(i-1.5)*min(14,scale*4);
                double turn=abs(b-a);
                double bend=start+max(0,min((socket-start-turn-10),46+(i%3==0?14:0)));
                path(ink,1,cu,width(ink,i),false,start,a,bend,a,bend+turn,b,axle,b);
                terminal(ink,1,socket,b);
                if(start!=PIN)via(ink,start,a,metal,6);
            }
        }
        double lamp=x+(SwitchJoints.SYMBOL_X-50)*scale;
        PanelHardware.pilots(ink,lamp,y,scale);
        // Both indicators take their feed from the fixed slide, behind the moving grip.
        for(int sign:new int[]{-1,1}) {
            double a=y+sign*5*scale,b=y+sign*15.5*scale;
            double bend=axle+19*scale;
            path(ink,1,cu,4.5,false,axle,a,bend,a,bend+abs(b-a),b,lamp,b);
            terminal(ink,1,axle+15*scale,a);
            terminal(ink,1,lamp-7*scale,b);
        }
        if(right && (ink.joins(RIGHT) || ink.joins(TOP))) {
            double end=ink.joins(RIGHT)?W-PIN:W-22;
            for(int i=0;i<2;i++) {
                double a=ROW[i*3],b=y+(i==0?-15.5:15.5)*scale;
                double bend=min(end-abs(b-a)-8,lamp+10*scale);
                path(ink,1,cu,5,false,lamp,b,bend,b,bend+abs(b-a),a,end,a);
                terminal(ink,1,lamp+7*scale,b);
                if(!ink.joins(RIGHT))via(ink,end,a,metal,7.5);
            }
        }
    }

    /** A relay sits between the four standard bus pins and the local slide.
     * A paired station has less room and uses the direct loom instead. */
    private static void relay(WorldInk ink,double start,double socket,double y,int metal,int cu) {
        var type=stock(ink);
        int bank=switch(type) {
            case BRONZE -> 2;
            case STEEL -> 3;
            case COBALT -> 4;
            case DURATIUM -> 5;
            default -> throw new IllegalArgumentException();
        };
        double l=start+21,r=l+30+5*bank,cx=(l+r)*.5;
        int cast=iron(ink),dark=shade(cast,.43),edge=shade(metal,1.36);
        var m=ink.mould;
        for(int i=0;i<ROW.length;i++) {
            path(ink,1,cu,width(ink,i),false,start,ROW[i],l,ROW[i]);
            if(start!=PIN)via(ink,start,ROW[i],metal,6);
            terminal(ink,1,l,ROW[i]);
        }
        // Each finger has a straight landing at both ends. Stagger bends to
        // maintain separation as the returning pair approaches the carriage.
        for(int i=0;i<bank*2;i++) {
            double f=i-bank+.5;
            double a=187+f*110/(bank*2-1),b=y+f*14;
            double bend=r+12+abs(f)*4;
            double turn=abs(b-a);
            int colour=abs(f)<1?metal:cu;
            path(ink,1,colour,abs(f)<1?5:3.4,false,r,a,bend,a,bend+turn,b,socket,b);
            terminal(ink,1,r,a);
            terminal(ink,1,socket,b);
        }
        if(type==PanelStock.BRONZE) {
            for(int i=0;i<2;i++) {
                double top=114+i*77;
                m.shoe(l,top,r-l,68,2.6,6,cast,metal);
                for(int k=0;k<6;k++) m.shoe(l+5,top+7+9*k,r-l-10,7,6.1,9,metal,edge);
            }
            return;
        }
        m.shoe(l,111,r-l,152,2.6,5,cast,metal);
        m.shoe(l+4,116,r-l-8,142,5.1,6,dark,shade(metal,.64));
        if(type==PanelStock.STEEL) {
            for(int sign:new int[]{-1,1}) {
                double x=cx+sign*9;
                ConsoleFace.tube(ink,x-5,142,10,89,metal);
                for(int cy:new int[]{142,230}) m.shoe(x-7,cy-8,14,16,6.2,10,metal,edge);
            }
            for(int cy:new int[]{124,250}) CornerPlate.bolt(ink,cx,cy,7,6.2,2,metal);
        } else {
            for(int sign:new int[]{-1,1}) {
                double y0=187+sign*47;
                for(int k=-1;k<=1;k++) {
                    double x=cx+k*11;
                    ink.slab(x-2,y0-21,4,42,6.1,6.35,cast,metal);
                    m.shoe(x-4,y0-9,8,18,6.4,8,metal,edge);
                }
            }
            if(type==PanelStock.COBALT) {
                for(int k=-2;k<=2;k++)
                    m.shoe(l+5,184+k*10,r-l-10,7,6.4,11,metal,edge);
            } else {
                m.hex(cx,187,24,6.5,21,10,metal);
                m.hex(cx,187,21,10,15,11,dark);
                m.hex(cx,187,15,11,10,13,edge);
                m.hex(cx,187,10,13,0,13,0xd3fff1);
            }
        }
    }

    private static void fromAbove(WorldInk ink,int side,double end,int cu) {
        double y=65-Y;
        path(ink,side,cu,4,false,76,y,49,y,14,y+35,14,ROW[0]-(end-14),end,ROW[0]);
    }

    static void switchRail(WorldInk ink,boolean paired) {
        int trim=alloy(ink);
        for(int side:new int[]{1,-1}) {
            if(!paired) {
                // Independent switches keep separate feedthroughs and return traces.
                path(ink,side,trim,4.5,false,87,75,87,12,119,-20,192,-20,220,8,220,77);
                path(ink,side,shade(trim,.86),3.8,false,104,76,104,21,131,-6,185,-6,205,14,205,76);
                via(ink,side==1?119:W-119,-20,trim,7.4);
                via(ink,side==1?192:W-192,-20,trim,7.4);
            }
            path(ink,side,trim,5,false,50,204,50,312,86,348,153,348);
            path(ink,side,shade(trim,.77),3.8,false,64,211,64,307,90,333,158,333);
            via(ink,side==1?86:W-86,348,trim,6);
        }
    }
}
