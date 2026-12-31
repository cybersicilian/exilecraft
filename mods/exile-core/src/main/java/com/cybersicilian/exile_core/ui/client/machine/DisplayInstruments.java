package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.DisplayKeys;
import com.cybersicilian.exile_core.multiblock.panel.DisplayView.Face;
import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Hardware.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.DisplayReading;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.network.chat.Component;

/** Compact versions of the station's instruments, drawn from public measurements.
 * A stock contact reports presence only. Neither colour nor motion implies a quantity. */
final class DisplayInstruments {
    private DisplayInstruments() {}
    private static final int[] INLET={4,4,21,14,4}, OUTLET={4,14,21,4,4};
    private static final int[] BOLT={12,6,31,12,6};
    private static final Area DIAL=new Area(83,2,362,362);

    static Area dialArea(boolean controls) { return controls?new Area(135,4,258,258):DIAL; }

    static void show(WorldInk ink,DisplayMotion d,boolean distant) {
        var reading=d.view.link().reading();
        var page=d.view.page();
        int i=page.index();
        var face=d.view.face();
        boolean controls=!d.pages.isEmpty();
        if(face==Face.TAP) {
            DisplayRelay.tap(ink,d,controls,distant);
            return;
        }
        if(distant) {
            if(i>=0) PanelMeters.distant(ink,DIAL,d.motion.travel(i),d.motion.needle(i));
            if(d.view.leader() || face==Face.STATE || i<0) DisplayButtons.pilot(ink,d,i<0?264:431,154,i<0?3.2:2.4);
            return;
        }
        switch(face) {
            case DIAL -> dial(ink,d,i,reading,controls);
            case STOCK -> stock(ink,reading,controls);
            case OVERVIEW, CLOCK -> {
                boolean wide=face==Face.CLOCK;
                var shape=DisplayKeys.Clock.frame(controls,!wide);
                clock(ink,shape.x(),shape.y(),shape.size(),d.stroke(),reading.drive().period(),wide);
                if(!wide) contacts(ink,reading,shape);
                else {
                    CaseFittings.riser(ink,76,38,controls?202:281,1);
                    CaseFittings.riser(ink,452,38,controls?202:281,-1);
                }
            }
            case STATE -> DisplayRelay.state(ink,d,controls);
            case OFF, TAP -> {}
        }
    }

    private static void dial(WorldInk ink,DisplayMotion d,int i,DisplayReading reading,boolean controls) {
        var sample=reading.dials().get(i);
        var scale=d.motion.scale(i,d.plate.gauges().get(i));
        double v=d.motion.needle(i);
        var face=dialArea(controls);
        if(scale.energy() || sample.unit().equals("exile_core.display.joules")) {
            charge(ink,face,v,scale);
            return;
        }
        if(ink.close) {
            CaseFittings.dialSeat(ink,face.cx(),face.cy(),face.w(),face.w()+10);
            int brass=alloy(ink);
            for(int i1=0;i1<2;i1++) {
                double x=i1==0?face.x()-9:face.end()+9;
                ink.mould.shoe(x-8,face.cy()-29,16,58,1.6,8,shade(brass,.61),brass);
                stud(ink,x,face.cy(),7,brass);
            }
        }
        PanelMeters.console(ink,face,scale,d.motion.travel(i),v);
    }

    static void charge(WorldInk ink,Area face,double q,PanelMeters.Faceplate scale) {
        int brass=alloy(ink),cast=iron(ink);
        double x=face.cx(),y=face.cy(),h=face.h()*.58,w=face.w()*1.04;
        double left=x-w/2,top=y-h/2;
        CaseFittings.well(ink,left-13,top-22,w+26,h+44,14,31,12,cast,brass);
        double step=w/5;
        for(int i=0;i<5;i++) {
            double v=clamp(q*5-i,0,1),cx=left+(i+.5)*step,r=step*.342;
            int light=ink.finish.light();
            ink.slab(cx-r,top,r*2,h,2,6,shade(cast,.63),0x171516);
            ink.solid(cx-r*.63,top,r*1.26,h,6.1,shade(brass,.28),ink.light);
            double level=(h-16)*v;
            if(level>.3) {
                double y1=top+h-8-level;
                ink.solid(cx-r*.68,y1,r*1.36,level,6.3,shade(light,.82),ink.print);
                ink.solid(cx-r*.3,y1,r*.57,level,6.42,shade(light,1.54),ink.print);
                ink.solid(cx-r*.62,y1,r*1.24,min(level,4),6.6,0xfffff2ca,ink.print);
            }
            ink.solid(cx-r*.81,top+10,2.6,h-20,7.01,0x9ce3f7f5,ink.print);
            for(int j=1;j<5;j++)ink.solid(cx+r*.42,top+8+(h-16)*.2*j,r*.45,2.5,7.5,0xffd2b067,ink.print);
            if(ink.close)ink.pane(cx-r+1,top+8,2*r-2,h-16,9.2);
            for(double t:new double[]{top-11,top+h-9}) {
                ink.mould.shoe(cx-r-4,t,2*r+8,20,3,13,shade(brass,.87),shade(brass,1.42));
                ink.solid(cx-r+2,t+4,2*r-4,2,13.3,shade(brass,1.54),ink.print);
            }
        }
        glyph(ink,x,top-43,6.3,0xffd575,BOLT,12);
        double label=top+h+36;
        ink.mould.shoe(x-w*.53,label-12,w*1.06,46,3,9,0x211712,brass);
        ink.plane(11.1);
        ink.text(scale.figure(),x,label+10,w*.97,30,CREAM);
    }

    /** The long hand is the actual stroke. A short hand follows the same clock,
     * including holds. Period is shown only where known. */
    static void clock(WorldInk ink,double x,double y,double size,double q,int ticks,boolean period) {
        int trim=alloy(ink),cast=iron(ink);
        double k=size/294.;
        ink.push(x*(1-k),y*(1-k),k,k);
        CaseFittings.dialSeat(ink,x,y,294,309);
        ink.plane(5);
        ink.mould.ring(x,y,139,139,4.6,.001,5.05,0x211c18);
        ink.mould.ring(x,y,137,137,5.1,.97,6.2,shade(trim,.96));
        for(int j=0;j<60;j++) {
            ink.pivot(x,y,j*6);
            double h=j%5==0?22:8;
            ink.solid(x-1.7,y-127,3.4,h,7.4,j%5==0?0xffffdda5:0xffb1946f,ink.print);
            ink.pop();
        }
        ink.plane(7.8);
        for(int i:new int[]{0,1,3}) {
            double theta=PI*i/2;
            ink.text(Integer.toString(25*i),x+sin(theta)*83,y-cos(theta)*83,40,20,CREAM);
        }
        double a=2*PI*q;
        double px=x+sin(a)*102,py=y-cos(a)*102;
        ink.plane(8);
        ink.rule(x+2,y+3,px+2,py+3,9,0x870b0705);
        ink.plane(8.4);
        ink.rule(x,y,px,py,7.4,0xffc34f23);
        ink.rule(x,y,px,py,2.6,0xfffbd9ad);
        if(ticks>0 && period) {
            double s=q*ticks/20.*PI/30;
            ink.rule(x,y,x+sin(s)*63,y-cos(s)*63,5.7,0xff71bfc6);
        }
        ink.mould.ring(x,y,16,16,8.7,.73,14,trim);
        ink.mould.ring(x,y,12,12,14,0,15,shade(trim,1.47));
        ink.mould.shoe(x-68,y+42,136,45,9.8,15.5,0x211a13,trim);
        ink.plane(16.2);
        ink.text(round(100*q)+"%",x,y+64,117,34,CREAM);
        if(period && ticks>0) {
            double crown=CaseFittings.tablet(ink);
            ink.mould.shoe(x-88,y+104,176,40,9,crown,shade(cast,.66),trim);
            ink.plane(crown+.77);
            String periodText=java.math.BigDecimal.valueOf(ticks*5L,2).stripTrailingZeros().toPlainString();
            ink.text(Component.translatable("exile_core.display.duration.seconds",periodText),x,y+124,149,27,CREAM);
        }
        if (ink.close) ink.pane(x-94,y-94,188,188,18);
        ink.pop();
    }

    private static void contacts(WorldInk ink,DisplayReading r,DisplayKeys.Clock shape) {
        double k=shape.scale(),x=shape.contactX();
        ink.push(x*(1-k),shape.top(),k,k);
        CaseFittings.well(ink,x-77,11,154,284,13,28,9,iron(ink),alloy(ink));
        if(r.drive().has(IN) && r.drive().has(OUT)) {
            contact(ink,r,IN,x,79,47);
            contact(ink,r,OUT,x,226,47);
            int brass=alloy(ink);
            ink.slab(x-23,145,46,16,2,4,shade(brass,.38),shade(brass,.81));
            ink.solid(x-21,147,42,3,4.3,shade(brass,1.47),ink.print);
        } else contact(ink,r,r.drive().has(IN)?IN:OUT,x,153,53);
        ink.pop();
    }

    private static void stock(WorldInk ink,DisplayReading r,boolean compact) {
        double k=compact?.86:1;
        ink.push(264*(1-k),compact?0:15,k,k);
        int brass=alloy(ink);
        boolean pair=r.drive().has(IN) && r.drive().has(OUT);
        if(pair) ConsoleFace.tube(ink,216,139,96,30,brass);
        else {
            for(int i=0;i<2;i++) CaseFittings.riser(ink,i==0?105:423,42,227,i==0?1:-1);
        }
        for (int i=0;i<2;i++){
            int flag=i==0?IN:OUT;
            if(!r.drive().has(flag)) continue;
            int x=pair?133+262*i:264;
            CaseFittings.well(ink,x-101,27,202,251,19,30,12,iron(ink),brass);
            contact(ink,r,flag,x,126,69);
            ink.plane(15);
            ink.text(Component.translatable("exile_core.display."+(i==0?"input":"output")),x,227,152,32,CREAM);
        }
        ink.pop();
    }
    private static void contact(WorldInk ink,DisplayReading r,int flag,double x,double y,double radius) {
        int metal=alloy(ink);
        boolean lit=(r.stock()&flag)!=0;
        int hue=lit?(flag==IN?0x53c9b8:0xe9ac49):0x362d25;
        int mark=lit?0x241910:0xcfbb95;
        ink.mould.ring(x,y,radius+7,radius+7,2,.92,7,shade(iron(ink),.39));
        ink.mould.ring(x,y,radius,radius,6.8,.83,12,metal);
        ink.mould.ring(x,y,radius*.84,radius*.84,11.6,0,12.6,shade(hue,.89));
        ink.plane(13);
        if(lit)ink.shade(InstrumentSprite.HALO,x-radius*1.25,y-radius*1.25,radius*2.5,radius*2.5,hue,.28);
        glyph(ink,x,y-2,radius*.177,mark,flag==IN?INLET:OUTLET,14);
        ink.solid(x-radius*.42,y+radius*.49,radius*.84,4,14,lit?0xffffefa7:0xff665244,ink.print);
        ink.solid(x-radius*.27,y-radius*.62,radius*.48,3,14,WorldInk.alpha(.64,0xfffef4),ink.print);
        if(ink.close) {
            ink.mould.ring(x,y,radius*.86,radius*.86,12.5,.947,13.6,shade(metal,1.27));
            ink.pane(x-radius*.58,y-radius*.58,1.16*radius,1.16*radius,14.7);
        }
    }
}
