package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

/** Short stock window. Each drum travels directly between two reported digits.
 * An unfamiliar figure or a unit is left intact behind a single piece of glass. */
final class FaceRegister {
    private String reading="";
    private int before,value;
    private long started,seen;
    private boolean numeric;

    static boolean digits(String text) {
        if(text.isEmpty() || text.length()>6)return false;
        for(int i=0;i<text.length();i++)if(text.charAt(i)<'0' || text.charAt(i)>'9')return false;
        return true;
    }

    void sample(String text,long now) {
        boolean first=now<seen || now-seen>400 || reading.isEmpty();
        seen=now;
        if(!first && reading.equals(text))return;
        boolean step=!first && numeric;
        reading=text;
        numeric=digits(text);
        int next=numeric?Integer.parseInt(text):0;
        before=step && numeric?value:next;
        value=next;
        started=now;
    }

    double age(long now,int ms) {
        if(before==value)return 1;
        double q=clamp((now-started)/(double)max(1,ms),0,1);
        return q*q*(3-2*q);
    }

    /** One rotating drum, also used by the lifetime output counter. */
    static void digit(InstrumentCanvas ink,long was,long next,double direction,double age,
                      double x,double y,double w,double h,int inkColour) {
        if(was==next || age>=1)ink.text(Long.toString(next),x,y,w,h,inkColour);
        else {
            CabinetType.reel(ink,Long.toString(was),x,y,w,h,-direction*age,inkColour);
            CabinetType.reel(ink,Long.toString(next),x,y,w,h,direction*(1-age),inkColour);
        }
    }

    void draw(WorldInk ink,Area b,PanelMeters.Faceplate label,Travel travel,double share,long now) {
        sample(label.figure(),now);
        int steel=iron(ink),gold=alloy(ink);
        double w=b.w()-6,h=min(b.h()-5,62),x=b.cx()-w*.5,y=b.cy()-h*.5;
        CaseFittings.well(ink,x,y,w,h,5,11,5.3,shade(steel,.75),gold);
        double centre=b.cy()-3.2;
        double span=min(124,w*.50),left=x+w-span-12;
        if(numeric) {
            int n=max(3,max(reading.length(),Integer.toString(before).length()));
            double pitch=min(span/n,22);
            left=x+w-pitch*n-14;
            int div=1;
            for(int i=n-1;i>=0;i--) {
                double dx=left+i*pitch;
                ink.plane(3.2);
                ink.die(RackSprite.REEL,dx,centre-11.8,pitch,23.6);
                ink.plane(max(7.2,ink.depth()+.45));
                digit(ink,before/div%10,value/div%10,signum(value-before),age(now,travel.ms()),
                        dx+pitch*.5,centre,pitch*.80,13.2,CabinetInk.CREAM);
                if(i>0)div*=10;
            }
        } else {
            ink.plane(7);
            ink.text(reading,left+span*.5,centre,span-4,13.2,CabinetInk.CREAM);
        }
        ink.plane(7.2);
        double spanLeft=left-x-25;
        ink.text(label.name(),x+18+spanLeft*.5,centre,spanLeft,13,CabinetInk.LETTER);
        // The fractional scale is also readable when a formatted figure is not numeric.
        double rail=w-32;
        ink.solid(x+16,b.cy()+11.1,rail,3.5,5.4,0xff100b07,ink.light);
        ink.solid(x+16,b.cy()+11.3,rail*share,2.9,5.6,shade(gold,1.52),ink.print);
        for(int i=1;i<8;i++) ink.solid(x+16+rail*i/8,b.cy()+11.2,1,3.3,5.8,0xff311e12,ink.light);
        if(ink.close) {
            ink.pane(left-1,centre-11.7,x+w-12-left+2,23.4,ink.depth()+1);
            if(ink.shell.fasteners())for(int side=-1;side<=1;side+=2)
                stud(ink,b.cx()+side*(w*.5-9),b.cy(),2.8,gold);
        }
    }
}
