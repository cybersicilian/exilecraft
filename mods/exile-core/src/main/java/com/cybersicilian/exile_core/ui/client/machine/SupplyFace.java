package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.FaceLayout.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import net.minecraft.network.chat.Component;

/** The backing changes with the available space. The glass and contents are the
 * same in a narrow line between elbows and in a deep, standalone casting. */
final class SupplyFace {
    private SupplyFace() {}

    static int band(Area box) { return box.w()>=88 && box.h()>=78?20:0; }

    static void draw(WorldInk ink,Pocket pocket,PanelMeters.Faceplate label,FaceGlass.Sight sight,double q,long now) {
        Area box=pocket.box();
        int foot=band(box);
        var b=foot==0?box:new Area(box.x(),box.y(),box.w(),box.h()-foot);
        if(pocket.style()==Style.GLASS) {
            if(b.w()>=83) jacket(ink,b);
            glass(ink,b,sight,q,now);
        } else cells(ink,b,sight,q,now);
        if(foot==0)return;
        // Use the exact numerator from this scale, not a rounded needle position.
        // The full range is still available on focus and on the equipment page.
        double w=min(118,b.w()-14),x=b.cx()-w*.5,y=b.bottom()+.5;
        int gold=alloy(ink);
        ink.mould.shoe(x,y,w,foot-1,2.12,7,shade(iron(ink),.51),gold);
        ink.solid(x+2.1,y+1.5,w-4.2,foot-4.1,7.12,0xff191211,ink.light);
        ink.solid(x+3,y+1.67,w-6,1.2,7.3,0xff060708,ink.light);
        ink.plane(8.1);
        ink.lettering(Component.literal(label.engraving(true)),b.cx(),y+9.7,w-10,15,0xffffe1a2,false);
    }

    private static void jacket(WorldInk ink,Area b) {
        int brass=alloy(ink),metal=iron(ink);
        double width=min(92,b.w()-10),x=b.cx()-width/2,y=b.y()+2,h=b.h()-4;
        CaseFittings.well(ink,x,y,width,h,6.2,11.4,6.4,metal,brass);
        if(!ink.close)return;
        // Two turned tie rods retain the vessel between the top and bottom nuts.
        for(int side=-1;side<=1;side+=2) {
            double cx=b.cx()+side*(width/2-12);
            ink.slab(cx-2.6,y+9,5.2,h-18,2.41,5.49,shade(metal,.6),shade(brass,.69));
            ink.solid(cx-1.7,y+10,1.38,h-20,5.61,shade(brass,1.31),ink.print);
            for(int end=0;end<2;end++) {
                double pin=y+10+end*(h-20);
                double from=side<0?cx:b.cx()+20;
                ink.mould.shoe(from,pin-3.4,abs(cx-b.cx())-20,6.8,2.51,6.1,shade(metal,.7),metal);
                ink.mould.shoe(cx-4.3,pin-4.2,8.6,8.4,2.38,7.3,shade(brass,.55),brass);
                ink.solid(cx-2.95,pin-1.1,5.9,1.8,7.5,0xff392210,ink.light);
            }
        }
    }

    static void glass(WorldInk ink,Area b,FaceGlass.Sight sight,double q,long now) {
        double x=b.cx()-14,y=b.y()+12,h=b.h()-24;
        int gold=alloy(ink);
        int cast=iron(ink);
        ink.mould.shoe(x-8,y-3,44,h+6,1.12,3.7,shade(cast,.55),gold);
        ink.solid(x,y,28,h,3.83,0xff14171b,ink.light);
        if(ink.close) {
            for(int side=-1;side<=1;side+=2) {
                double rail=b.cx()+side*17.4;
                ink.slab(rail-2.15,y,4.3,h,3.7,8.1,shade(cast,.54),cast);
                ink.solid(rail-1.55,y,1.45,h,8.3,shade(gold,1.18),ink.print);
                ink.solid(rail+.8,y,1.18,h,8.25,shade(cast,.48),ink.light);
            }
        }
        ink.plane(4.2);
        if (sight!=null) {
            var sample=sight.medium();
            q=sample.fill();
            if (sample.present()) {
                double sx=28./36,sy=h/44;
                ink.push(x-17.5*sx,y-9*sy,sx,sy);
                MediumArt.surface(ink,sample,sight.wave().turn(now,sample.pace()),sight.wave().impulse(now));
                ink.pop();
            }
        } else {
            // Level is independent from identity. Never fill an unknown glass with a guessed liquid.
            ink.plane(5.7);
            double markY=y+h*(q>.5?.76:.24);
            // Stay in the half opposite the level mark, between the two collars.
            ink.text("?",b.cx(),markY,26,min(ink.em(17,34),h*.34),0xffe7e6dc);
        }
        ink.solid(x-2,y+h*(1-q)-1,32,2.1,5.5,0xffeee6c5,ink.print);
        for(int j=0;j<7;j++)ink.solid(x-5,y+h*j/6.,j%3==0?10:6,1.3,5.85,0xffd6bb87,ink.print);
        ink.solid(x+3+ink.eyeX*1.5,y,2.3,h,6.18,0x76dcffff,ink.print);
        ink.solid(x+23.5+ink.eyeX,y,.92,h,6.26,0x47bbffff,ink.print);
        ink.pane(x,y,28,h,6.4);
        for(int j=0;j<2;j++) {
            double cap=y-8+j*(h-3);
            ink.mould.shoe(x-10,cap,48,12,2.6,11.7,shade(gold,.85),shade(gold,1.39));
            if(!ink.close)continue;
            ink.solid(x-6,cap+2,40,1.13,11.86,shade(gold,1.51),ink.print);
            ink.solid(x-6,cap+8.3,40,1.37,11.9,shade(gold,.46),ink.light);
            if(ink.shell.fasteners()) for(int side=-1;side<=1;side+=2) {
                ink.plane(12.12);
                ink.die(InstrumentSprite.SCREW,b.cx()+side*17.5-3.3,cap+2.7,6.6,6.6);
            }
        }
    }

    private static void cells(WorldInk ink,Area b,FaceGlass.Sight sight,double q,long now) {
        var surface=sight==null?null:sight.medium();
        if(surface!=null)q=surface.fill();
        // A numeric reading alone still moves the gauge, with plain, unlit inserts.
        int tint=surface==null?0x9ba4ae:surface.colour(0x9ba4ae);
        int brightness=surface==null || surface.light()==0?ink.light:ink.print;
        double flash=sight==null?0:sight.wave().impulse(now);
        double direction=sight==null?0:sight.direction();
        double turn=sight==null?0:sight.wave().turn(now,surface.pace());
        int metal=iron(ink);
        double limit=min(10,(b.w()-39)*.5);
        double x=b.x()+limit,y=b.y()+4,w=b.w()-2*limit,h=b.h()-8;
        int gold=alloy(ink);
        CaseFittings.well(ink,x,y,w,h,6,10,7.8,metal,gold);
        double span=(h-19)/5;
        if(ink.close)for(int side=-1;side<=1;side+=2) {
            double contact=b.cx()+side*(w*.5-9);
            ink.slab(contact-1.5,y+9,3,h-18,2.3,5.7,shade(gold,.63),shade(gold,.89));
            ink.solid(contact-1,y+9,.9,h-19,5.81,shade(gold,1.37),ink.print);
        }
        for (int i=0;i<5;i++) {
            double level=clamp(q*5-i,0,1);
            double yp=y+h-9-span*(i+1);
            ink.mould.shoe(x+11,yp+.75,w-22,span-1.5,2.38,4.4,shade(metal,.39),shade(metal,.8));
            if(ink.close) {
                for(int side=-1;side<=1;side+=2) {
                    double neck=b.cx()+side*(w*.5-11.7);
                    ink.mould.shoe(neck-2.26,yp+span*.2,4.52,span*.60,3.5,6,
                            shade(gold,.69),shade(gold,1.16));
                }
                ink.solid(x+14,yp+span*.22,w-28,1.12,4.56,0x53eaceff,ink.print);
            }
            if (level>0) {
                double fill=(w-30)*level;
                double v=surface==null?0:surface.light()/15.;
                int core=shade(tint,1.12+v*.31);
                ink.solid(x+15,yp+2.35,fill,span-4.7,4.65,shade(tint,.68+v*.44),brightness);
                ink.solid(x+15,yp+span*.33,fill,span*.34,4.9,core,brightness);
                if(v>0)ink.solid(x+10,yp,w-20,span,5,WorldInk.alpha(.28*v*level,tint),brightness);
                if(ink.close && flash>0 && fill>3) {
                    double dx=direction<0?1-turn:turn;
                    ink.solid(x+15+dx*(fill-2),yp+1.9,2,span-3.8,5.09,
                            WorldInk.alpha(flash*.82,0xfff9d9),brightness);
                }
            }
        }
        ink.pane(x+8,y+8,w-16,h-16,6.92);
    }
}
