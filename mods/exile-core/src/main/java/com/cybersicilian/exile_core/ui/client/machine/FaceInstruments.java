package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.FaceLayout.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.MachineRows.tr;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import net.minecraft.network.chat.Component;

/** A cluster shares one backplate. Only a glass, needle or socket has its own rim.
 * Offsets are in cabinet coordinates, independent of the mounting face and GUI scale. */
final class FaceInstruments {
    private FaceInstruments() {}

    static void bed(WorldInk ink,FaceLayout face,Era era,Rig rig,SwitchMotion handle) {
        int c=iron(ink);
        ink.stockFace(12,55,504,248+ink.extra(),1.05,shade(c,.69));
        ink.solid(12,55,504,4,1.12,0xaf110b09,ink.light);
        ink.solid(12,300+ink.extra(),504,3,1.13,shade(c,1.27),ink.light);
        var press=PressWindow.parts(rig,ink.shell.skin().radiance())!=null;
        FaceHarness.fit(ink,face,era,press);
        FaceCoupler.draw(ink,face,era,press);
        FaceCoupler.transmission(ink,face,handle);
    }

    static Area bay(Area b) {
        return new Area(b.x()+3,b.y()+4,b.w()-6,b.h()-FaceHarness.legend(b)-10);
    }

    static RackLayout.Plane seat(WorldInk ink,SwitchMotion h,Area b) {
        int legend=FaceHarness.legend(b);
        var bay=bay(b);
        var plane=ConsoleStation.fit(ink,h,bay);
        var spec=h.binding.spec();
        boolean trim=switch(spec.shape()) {
            case START,STOP,RESET,SELECTOR,FINE_TUNE,VALVE -> false;
            default -> true;
        };
        if (trim) {
            double s=plane.scale();
            double w=min(bay.w(),s*93+10),hgt=min(bay.h(),s*58+8);
            double x=bay.cx()-w*.5,y=bay.cy()-hgt*.5;
            CaseFittings.well(ink,x,y,w,hgt,5.1,12,5.8,shade(iron(ink),.86),alloy(ink));
        }
        if(ink.close && trim) {
            plane.enter(ink);
            ControlSeat.fit(ink,ink.shell.skin(),spec.shape());
            ink.pop();
        }
        legend(ink,h.binding.title(),b,legend);
        ink.plane(3);
        return plane;
    }

    private static void legend(WorldInk ink,Component name,Area b,int band) {
        double y=b.bottom()-band*.5,limit=min(18,band-2.),width=b.w()-16;
        var bounds=CabinetType.fit(ink.font.width(name),b.cx(),y,width,limit,false);
        double gap=(width-bounds.width())*.5-5;
        if(ink.close && gap>=8) {
            for(int i=0;i<2;i++) {
                double x=i==0?b.x()+8:b.end()-8-gap;
                ink.solid(x,y-1,gap,2.3,1.22,0xff150e09,ink.light);
                ink.solid(x,y+.75,gap,.79,1.55,shade(alloy(ink),.92),ink.light);
            }
        }
        ink.plane(12);
        ink.lettering(name,b.cx(),y,width,limit,0xfff4d99a,false);
    }

    static void blank(WorldInk ink,Area b) {
        double w=b.w()*.71,h=min(b.h()*.64,85);
        double x=b.cx()-w*.5,y=b.cy()-h*.5;
        ink.mould.shoe(x,y,w,h,1.2,4,iron(ink),shade(iron(ink),1.25));
        for (int i=0;i<3;i++) {
            double t=y+h*(.26+i*.2);
            ink.solid(x+w*.14,t,w*.72,h*.07,4.4,0xff171012,ink.light);
            ink.solid(x+w*.14,t+h*.07,w*.72,h*.031,4.6,shade(iron(ink),1.31),ink.light);
        }
    }

    static void meter(WorldInk ink,Pocket p,PanelMeters.Faceplate label,Travel travel,
                      double value,FaceGlass readings,long now) {
        var b=p.box();
        if (!(value>=0) || p.channel()>=0 && label==null) { blank(ink,b);return; }
        double q=clamp(value,0,1);
        switch(p.style()) {
            case ROUND -> {
                if(ink.close) CaseFittings.flange(ink,b);
                PanelMeters.mounted(ink,b,label,travel,q);
            }
            case CARVED,ENAMEL -> dial(ink,b,label,q,p.style()==Style.CARVED);
            case GLASS, CELLS -> SupplyFace.draw(ink,p,label,readings.get(p),q,now);
            case REGISTER -> readings.counter(p).draw(ink,b,label,travel,q,now);
            default -> throw new IllegalArgumentException("Expected a reading");
        }
    }

    private static void dial(WorldInk ink,Area b,PanelMeters.Faceplate label,double q,boolean wood) {
        int edge=alloy(ink),caseMetal=iron(ink);
        int pigment=wood?0xfff9d48c:0xff342017;
        double legend=wood?25:17,x=b.x()+4,y=b.y()+4,w=b.w()-8,h=b.h()-legend-6;
        double radius=min(w*.461,h*(wood?.81:.61));
        if (wood) {
            h=min(h,radius*1.67);
            y+=max(0,(b.h()-legend-h)*.42);
        }
        double cx=b.cx(),cy=y+h*(wood?.79:.86);
        CaseFittings.well(ink,x,y,w,h,wood?8:6,wood?18:12,7.8,caseMetal,edge);
        // The common well has a floor at 2.11 and a cast lip shadow at
        // 2.22. Lay the scale over that floor, then the ink, then the hand.
        int dial=wood?0xff492815:0xfff5e3b4;
        if(wood)ink.stockFace(x+8,y+8,w-16,h-16,2.38,dial);
        else {
            ink.solid(x+6,y+6,w-12,h-12,2.38,dial,ink.print);
            ink.solid(x+7,y+7,w-14,2.1,2.41,0xffb79863,ink.light);
            ink.solid(x+8,y+h-9,w-16,1.8,2.45,0xffc5a46b,ink.light);
        }
        ink.solid(x+8,y+7,w-16,5,2.49,0x41160c04,ink.light);
        ink.plane(2.58);
        double a=wood?1.05:1.13;
        int marks=wood?10:20;
        double r=radius*(wood?.96:.87);
        for(int i=0;i<=marks;i++) {
            double t=-a+2*a*i/marks,dx=sin(t),dy=-cos(t);
            double length=wood?(i%2==0?.17:.10):(i%5==0?.20:.115);
            int colour=!wood && i<=3?0xffb14b26:pigment;
            ink.rule(cx+r*dx,cy+r*dy,cx+r*(1-length)*dx,cy+r*(1-length)*dy,wood?4.2:i%5==0?2.9:1.5,colour);
        }
        if (wood) {
            for (int i=0;i<20;i++) {
                double z=(2*i/20.-1)*a,j=z+a/10;
                ink.rule(cx+r*.71*sin(z),cy-r*.71*cos(z),cx+r*.71*sin(j),cy-r*.71*cos(j),3.4,pigment);
            }
        }
        double theta=(q*2-1)*a;
        double tx=cx+sin(theta)*r*.85,ty=cy-cos(theta)*r*.85;
        ink.plane(4.15);
        ink.rule(cx+2,cy+1,tx+3,ty+2,wood?10:4.4,0x91130705);
        ink.plane(5.1);
        ink.rule(cx,cy,tx,ty,wood?10:4.6,wood?0xffac6426:0xffb22113);
        ink.rule(cx-1,cy-1,tx-1,ty-1,wood?4:1.35,wood?0xffffd984:0xffff6141);
        double pin=wood?11:7;
        ink.mould.ring(cx,cy,pin,pin,3.4,.89,7,0x342017);
        ink.mould.ring(cx,cy,pin*.89,pin*.89,7,.07,7.3,wood?edge:0x302120);
        ink.mould.shoe(cx-2.5,cy-2.5,5,5,7.16,8.07,edge,shade(edge,1.38));
        if (!wood) ink.pane(x+6,y+6,w-12,h-12,8.2);
        for(int i=0;i<2;i++)for(int j=0;j<2;j++)
            stud(ink,x+10+i*(w-20),y+10+j*(h-20),wood?4.4:3.4,edge);
        ink.plane(11.8);
        Component name=label==null?tr("dial.load"):label.name();
        if (wood) ink.lettering(name,cx,y-15,w-6,18,0xfffbe3ae,false);
        else ink.lettering(name,cx,y+h*.217,w*.72,min(h*.128,12),pigment,false);
        String reading=label==null?round(q*100)+"%":label.figure();
        ink.lettering(Component.literal(reading),cx,b.bottom()-legend*.48,w-8,wood?18:12.8,0xfff2dfb7,false);
    }
}
