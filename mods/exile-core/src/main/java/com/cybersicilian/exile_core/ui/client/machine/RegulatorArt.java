package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackPlate.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.SwitchArt.seat;
import static java.lang.Math.*;

/** Fixed engraving stays legible while the movement turns. Gold ticks indicate a proposed adjustment. */
final class RegulatorArt {
    private RegulatorArt() {}

    static void draw(InstrumentCanvas ink,SwitchMotion h,int axis,int requested) {
        var b=h.binding;
        var t=b.spec().travel();
        double position=seat(h,0), push=h.push();
        double pending=axis<0?-1:clamp(t.initial()+b.position(axis,requested)*t.reach(),0,1);
        switch(b.spec().shape()) {
            case SELECTOR -> {
                int n=b.main().max();
                double x=50,y=37.2;
                if (n<=6) for(int j=0;j<=n;j++) {
                    double a=toRadians(-150+120*b.position(0,j));
                    ink.mounted(CROWN,x+28*cos(a)-3,y+24*sin(a)-3,6,6,4.1);
                    String label=switch(j) { case 0 -> "I"; case 1 -> "II"; case 2 -> "III"; default -> Integer.toString(j+1); };
                    // The legend stays beyond the knob's projected sweep at either detent.
                    ink.elevation(3.1);
                    ink.text(label,x+43.5*cos(a),19+13.4*sin(a),15.2,8.2,CREAM);
                } else ticks(ink,x,y,27,-150,120,min(n,28),4,CREAM);
                ink.pivot(x,y,-60+120*position+push*2.5);
                ink.mounted(KNOB,x-20.2,y-20.2,40.4,40.4,11.8-.8*push);
                ink.pop();
            }
            case FINE_TUNE -> {
                ticks(ink,50,30,29,135,270,40,4,CREAM);
                rotate(ink,TRIM,50,30,47,47,270*position);
                double d=31-1.38*push;
                rotate(ink,FINE,50,30,d,d,-135+270*position);
                if (pending>=0) mark(ink,50,30,-135+270*pending,27);
            }
            case VALVE -> {
                ink.die(HOSE,0,19);
                arc(ink,49,38,38,208,27,CREAM); arc(ink,51,38,38,-28,-27,CREAM);
                ink.pivot(50,28.7,position*660+2*push);
                ink.mounted(WHEEL,24,2.7,52,52,11.6-push*.8);
                ink.pop();
                if (pending>=0) mark(ink,50,30,660*pending,27);
            }
            case THUMBWHEELS -> {
                int count=SwitchGesture.digits(b.main().max());
                double w=min(20,72./count);
                ink.die(DIGITS,8,2,84,56);
                int divisor=1;
                double roll=h.roll();
                for(int i=count-1;i>=0;i--) {
                    double x=50+(i+.5-count*.5)*w;
                    ink.die(BARREL,x-w*.48,13,w*.96,34);
                    ink.pivot(x,8.26,180); ink.die(MARKER,x-3.5,5.68,7,5.16); ink.pop();
                    ink.die(MARKER,x-3.5,49.2,7,5.16);
                    double offset=(h.active()==i?push:0);
                    String before=drum(h.previous(),divisor,b.main().max());
                    String after=drum(b.main().value(),divisor,b.main().max());
                    if (roll<1 && !before.equals(after)) {
                        double step=signum(b.main().value()-h.previous());
                        CabinetType.reel(ink,before,x,29.95,w*.61,10.4,-step*roll,CREAM);
                        CabinetType.reel(ink,after,x,29.95,w*.61,10.4,step*(1-roll),CREAM);
                    } else ink.text(after,x,29.95+offset,w*.61,10.4,CREAM);
                    divisor*=10;
                }
            }
            case THROTTLE -> {
                ink.die(TOOTHED,8,9,84,43);
                double a=clamp(-73+146*position,-75,75);
                ink.pivot(50,51,a);
                ink.die(ARM,44.3,10,11.4,41);
                ink.pop();
                double x=50+34*sin(toRadians(a)),y=51-34*cos(toRadians(a));
                ink.mounted(HANDLE,x-15.3,y-6+push,30.6,12,14-push);
                ink.elevation(7.9);
                ink.die(InstrumentSprite.HUB,41,42,18,18);
                if (pending>=0) mark(ink,50,51,-73+146*pending,34);
            }
            case FEED_RATE -> {
                ink.die(RAIL,5,23);
                for(int j=0;j<=16;j++) ink.tile(14+4.5*j,j%4==0?8:12,.8,j%4==0?8:4,0xfffce6ac);
                ink.text("−",7,12,9,8.7,CREAM);
                ink.text("+",94,12,9,8.7,CREAM);
                double x=10+80*position;
                ink.tile(12,32,max(0,x-12),4,0xffff9e20);
                ink.tile(12,33,max(0,x-12),1,0xffffe7a6);
                ink.mounted(THUMB,x-9.7,23+push,19.4,22,13-push);
                if (pending>=0) ink.die(MARKER,5.5+80*pending,43);
            }
            case LIMITS -> {
                ink.die(RAIL,5,21,90,18);
                double lo=10+80*position,hi=10+80*seat(h,1);
                ink.tile(lo,28.3,hi-lo,3.4,0xffffad1f);
                ink.tile(lo,29.3,hi-lo,.97,0xfffff5ad);
                for(int j=0;j<=20;j++) ink.tile(10+4*j,20-(j%5==0?6:3),.72,j%5==0?6:3,0xfffce2ab);
                ink.mounted(LOW,lo-9.8,6+(h.active()==0?push:0),19.6,20,10);
                ink.mounted(HIGH,hi-9.8,34-(h.active()==1?push:0),19.6,20,10);
                if (pending>=0) ink.tile(9.45+80*pending,23,1.1,14,0xfffff5c6);
            }
            case MIXTURE -> {
                for(int i=0;i<3;i++) {
                    int x=16+i*33;
                    ink.die(FADER,x-7,1.5);
                    for(int j=0;j<=10;j++) ink.tile(x+9,8+4.4*j,j%5==0?5:3,.67,0xffeac990);
                    double y=52-44*seat(h,i)+(h.active()==i?push:0);
                    ink.mounted(i==0?BLUE:i==1?IVORY_KNOB:BRONZE,x-12.5,y-6.5,25,13,11-(h.active()==i?push:0));
                    if (axis==i) ink.tile(x-13,51.4-44*pending,26,1.2,0xfffff3b7);
                }
            }
            case CRANK -> MountedSwitches.crank(ink,h.stroke(),push);
            case PLUNGER -> {
                double travel=sin(PI*h.stroke())*12+push*2;
                ink.die(HOSE,4,39,92,18);
                // Only the piston, handle and spring move. The outlet and bolted guide stay fixed.
                ink.mounted(ARM,45,8+travel,10,42-travel,5);
                ink.pivot(50,29,90);
                ink.mounted(SPRING,36+travel,21,29-travel,16,7);
                ink.pop();
                ink.mounted(PUMP,24,15,52,45,9);
                ink.mounted(PLUNGER,20,1+travel,60,15,13-1.5*push);
                arrow(ink,84,31,11,90,CREAM);
            }
            case WINDER -> {
                double a=h.stroke()*360;
                rotate(ink,GEAR,50,35,44,44,a);
                ink.die(PAWL,60,19);
                double width=9+49*abs(cos(toRadians(a+push*10)));
                ink.die(WIND,50-width*.5,1,width,31);
                ink.die(CROWN,44,30,12,12);
                arc(ink,50,30,28,142,-88,CREAM);
            }
            case SLIDE_GATE -> {
                double travel=17*(1-position)-push*2;
                ink.die(HOPPER,5,3,68,54);
                ink.mounted(GATE,20+travel,40,60,14.2,10-1.2*push);
                arrow(ink,84,24,14,0,CREAM);
            }
            default -> throw new AssertionError(b.spec().shape());
        }
    }

    private static void mark(InstrumentCanvas ink,double x,double y,double angle,double radius) {
        ink.pivot(x,y,angle);
        ink.die(MARKER,x-3.72,y-radius,7.44,6.24);
        ink.pop();
    }

    private static String drum(int value,int divisor,int max) {
        return max!=100 && value==max?"–":Integer.toString(value/divisor%10);
    }
}
