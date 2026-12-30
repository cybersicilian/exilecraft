package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.network.chat.Component;

/** Shared type sizes, cut plates and mounting pitch for every instrument. */
final class RackPlate {
    private RackPlate() {}

    static void print(InstrumentCanvas ink,Area box,Component title,Component value,int color) {
        ink.recess(box);
        ink.die(FASCIA,box.x(),box.y(),box.w(),box.h());
        double em=clamp(box.h()*.088,8,11.3);
        double w=min(box.w()-28,max(52,ink.font.width(title)*em/8+18));
        double y=box.y()+8;
        ink.die(LABEL,box.cx()-w*.5,y-7.3,w,14.6);
        ink.text(title,box.cx(),y-.15,w-14,em,CREAM);
        y=box.bottom()-8.25;
        w=min(box.w()-25,max(53,ink.font.width(value)*em/8+18));
        ink.die(NUMBER,box.cx()-w*.5,y-7.48,w,14.96);
        ink.text(value,box.cx(),y,w-13,em,color);
    }

    static void rotate(InstrumentCanvas ink,RackSprite cut,double x,double y,double width,double height,double degrees) {
        ink.pivot(x,y,degrees);
        ink.die(cut,x-width*.5,y-height*.5,width,height);
        ink.pop();
    }
    static void lamp(InstrumentCanvas ink,double x,double y,double r,boolean lit) {
        if (lit) ink.die(InstrumentSprite.HALO,x-r*1.72,y-r*1.72,r*3.44,r*3.44);
        ink.die(lit?HOT:COLD,x-r,y-r,2*r,2*r);
    }
    static void arrow(InstrumentCanvas ink,double x,double y,double size,double degrees,int rgb) {
        ink.pivot(x,y,degrees);
        int color=rgb|0xff000000;
        ink.rule(x-.52*size,y,x+.5*size,y,.13*size,color);
        ink.rule(x+.14*size,y-.35*size,x+.51*size,y+.025*size,.15*size,color);
        ink.rule(x+.14*size,y+.35*size,x+.51*size,y-.025*size,.15*size,color);
        ink.pop();
    }
    static void arc(InstrumentCanvas ink,double x,double y,double r,double start,double length,int rgb) {
        int count=max(6,(int)ceil(abs(length)/12));
        ink.managed(()->{
            for (int i=0;i<count;i++) {
                double a=toRadians(start+length*i/count),b=toRadians(start+length*(i+1)/count);
                ink.rule(x+cos(a)*r,y+sin(a)*r,x+cos(b)*r,y+sin(b)*r,.94,0xff000000|rgb);
            }
        });
        double t=toRadians(start+length);
        arrow(ink,x+cos(t)*r,y+sin(t)*r,5.2,start+length+signum(length)*90,rgb);
    }
    static void ticks(InstrumentCanvas ink,double x,double y,double radius,double start,double sweep,
                      int n,int interval,int rgb) {
        ink.managed(()->{
            for(int i=0;i<=n;i++) {
                boolean full=i%interval==0;
                ink.pivot(x,y,start+sweep*i/n);
                ink.tile(x+radius-(full?4.1:2.2),y-(full?.46:.27),full?4.1:2.2,full?.92:.54,0xff000000|rgb);
                ink.pop();
            }
        });
    }

    /** A small scribed nib in the margin marks an extra reading for this viewer. */
    static void annotation(InstrumentCanvas ink,Area tile,Component note) {
        if (note==null) return;
        double x=tile.end()-9,y=tile.bottom()-9;
        ink.rule(x-2.7,y+2.6,x+2.2,y-2.3,3.1,0xff291909);
        ink.rule(x-2.7,y+2.6,x+2.2,y-2.3,1.9,0xffffd977);
        ink.rule(x+.3,y-2.6,x+2.3,y-.5,.93,0xff301b10);
        ink.tile(x-4,y+3.2,1,1,0xffffedba);
    }
}
