package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentResponse.bounded;
import static com.cybersicilian.exile_core.ui.client.machine.RackPlate.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.network.chat.Component;

/** All twelve measurement faces share a hundred-unit horizontal datum. */
final class MeterArt {
    private static final int INK=0x39210e;
    private MeterArt() {}

    static void draw(InstrumentCanvas ink,MeterMotion motion) { draw(ink,motion,false); }

    static void draw(InstrumentCanvas ink,MeterMotion motion,boolean scaleOnLeft) {
        var s=motion.sample;
        double f=motion.measure();
        int n=s.dial().segments();
        switch(s.dial().face()) {
            case PRESSURE -> radial(ink,motion,false);
            case SPEED -> radial(ink,motion,true);
            case LOAD,BALANCE -> scale(ink,motion,s.dial().face()==InstrumentRack.Face.LOAD);
            case CYCLE -> stopwatch(ink,motion);
            case HEAT -> heat(ink,motion,scaleOnLeft);
            case TANK -> tank(ink,motion,scaleOnLeft);
            case FLOW -> {
                ink.die(TURBINE,0,3.5);
                MediumArt.pipe(ink,motion.medium,5,25,25,10,motion.turn());
                MediumArt.pipe(ink,motion.medium,70,25,25,10,motion.turn());
                rotate(ink,IMPELLER,50,30,37,37,360*motion.turn());
                ink.die(CROWN,46,26);
                if(s.amount()!=0) {
                    double x=100*motion.turn();
                    for (int j=0;j<4;j++) {
                        double u=(x+25*j)%100;
                        if (u>7 && u<18 || u>82 && u<93) ink.die(SPRITE,u-1.28,29+sin(u)*2,2.56,2.56);
                    }
                    arrow(ink,14,14,10,s.amount()<0?180:0,CREAM);
                }
            }
            case CHARGE -> {
                ink.die(SOCKETS,3,6,94,48);
                int tint=motion.medium.colour(s.dial().accent());
                double dx=82./n;
                for(int i=0;i<n;i++) {
                    double x=9+dx*i+.2,w=dx-.4;
                    ink.die(EMPTY_CELL,x,11,w,38);
                    double intensity=bounded(f*n-i);
                    if (intensity>0) {
                        ink.tint(AMBER_CELL,x,11,w,38,tint,intensity);
                        ink.tile(x+w*.37,19,w*.24,21,((int)(160*intensity))<<24|0xffee94);
                        ink.tile(x+w*.28,18,.58,4.6,0xaaffedb3);
                        ink.shade(InstrumentSprite.HALO,x-.1*dx,15,dx*1.22,29,tint,intensity*.72);
                    }
                }
                mark(ink,s,9,82,5);
            }
            case SIGNAL -> {
                double dx=88./n;
                ink.die(HOSE,4,48,92,9);
                for(int i=0;i<n;i++) {
                    double height=10+39.*i/max(1,n-1),x=6+i*dx;
                    ink.die(GEM_OFF,x,50-height,dx-.24,height);
                    double light=bounded(f*n-i);
                    if(light>0) {
                        ink.tint(GEM,x,50-height,dx-.24,height,s.dial().accent(),light);
                        ink.tile(x+.47,53-height,.51,max(0,height-5),0x92ffe4bd);
                        ink.tile(x+1,51-height,max(.32,dx-2.2),.42,0x99fffdb8);
                        ink.shade(InstrumentSprite.HALO,x-1,46-height,dx+1.8,height+6,s.dial().accent(),light*.75);
                    }
                }
                mark(ink,s,6,88,3.5);
            }
            case OUTPUT -> counter(ink,motion);
            case HISTORY -> history(ink,motion);
            default -> throw new IllegalArgumentException("Not a measurement face");
        }
    }
    private static void mark(InstrumentCanvas ink,MeterSample s,double left,double length,double y) {
        if(Double.isFinite(s.limit())) ink.die(MARKER,left+length*bounded(s.physical(s.limit()))-3.68,y-4,7.36,6.8);
    }
    private static void needle(InstrumentCanvas ink,double x,double y,double length,double degrees,boolean red) {
        ink.pivot(x,y,degrees-180);
        ink.die(red?FOIL:PIN,x-length,y-2.14,length+2,4.28);
        ink.pop();
        ink.die(CROWN,x-4.25,y-4.25,8.5,8.5);
    }
    private static void radial(InstrumentCanvas ink,MeterMotion m,boolean wide) {
        var s=m.sample;
        int n=s.dial().segments();
        // The pointer sweeps inside the printed figures. The tick track joins it
        // to the scale even at a detent directly in line with a number.
        double y=wide?45.52:30.25,r=wide?24:16.2,begin=wide?202:146,span=wide?136:248;
        if (wide) ink.die(SWEEP,6,6); else ink.die(RIM,19.5,-.25,61,61);
        if(Double.isFinite(s.limit())) {
            double d=bounded(s.physical(s.limit()));
            ink.managed(()->{
                for(int j=0;j<24;j++) {
                    ink.pivot(50,y,begin+span*(d+(1-d)*j/24));
                    ink.tile(50+r-3.7,-.85+y,3.7,1.7,0xffba3416);
                    ink.pop();
                }
            });
            ink.pivot(50,y,begin+span*d+90);
            ink.die(MARKER,46.03,y-r-3.16,7.94,7);
            ink.pop();
        }
        ticks(ink,50,y,r,begin,span,n,max(1,n/4),CREAM);
        for(int i=0;i<5;i++) {
            double t=i*.25,a=toRadians(begin+span*t),rho=wide?30.45:21.05;
            ink.text(s.legend(t),50+rho*cos(a),y+rho*sin(a),wide?13.4:10,wide?5.86:5.32,CREAM);
        }
        if(!wide) ink.text(MeterSample.unit(s.point()),50,48.5,15,5.7,CREAM);
        if (!wide && m.medium.present()) MediumArt.window(ink,m.medium,7,31,10,30);
        needle(ink,50,y,r-.9,begin+span*clamp(m.travel(),-.03,1.03),s.warning());
    }

    private static void scale(InstrumentCanvas ink,MeterMotion m,boolean load) {
        var s=m.sample;
        double y=load?10:6;
        ControlSeat.beam(ink,m.drive.skin,load);
        if (load) {
            for (int i:new int[]{16,78}) {
                ink.die(InstrumentSprite.ARM,i,3,5,23);
                ink.die(CROWN,i-1.55,.5);
            }
            double x=17.2+65.6*m.measure();
            ink.die(SPRING,16,1.6,max(3,x-15),7.55);
            ink.die(SPRING,x,1.6,max(3,84-x),7.55);
            ink.die(InstrumentSprite.ARM,48,36,4,18);
            double offset=2.1*sin(PI*m.measure());
            var actual=m.medium.sample();
            if (m.medium.present() && actual.kind()==PanelResource.Kind.ITEM) {
                ink.die(NUMBER,39,42-offset,22,17);
                ink.item(actual.item(),50,50.5-offset,14,false,false);
            } else ink.die(WEIGHT,41.55,43-offset,17,15);
        }
        ink.die(IVORY,6,y);
        int n=s.dial().segments();
        for(int i=0;i<=n;i++) {
            double a=i/(double)n,x=16+68*a,offset=5*pow(2*a-1,2);
            boolean big=i%max(1,n/4)==0;
            double at=y+(load?5.3:26.6)+offset;
            ink.rule(x,at,x+(load?1:-1)*(.5-a)*2,at+(load?1:-1)*(big?5:2.6),big?.88:.48,0xff331c0b);
        }
        for(int i=0;i<5;i++) {
            double t=i*.25;
            ink.lettering(Component.literal(s.legend(t)),19+62*t,y+15.7+4.6*pow(2*t-1,2),14.6,6.26,INK,false);
        }
        if (load) {
            double x=16+68*m.measure(),d=pow(2*m.measure()-1,2);
            ink.die(MARKER,x-3.88,y+1+4.73*d,7.76,9.84);
        } else {
            arrow(ink,22,17,8.9,180,0xad3011); arrow(ink,78,17,8.9,0,0x197332);
            ink.die(HOSE,26,48,48,10);
            double x=16+68*m.measure(),v=y+22.4+5*pow(2*m.measure()-1,2);
            needle(ink,50,49,hypot(x-50,v-49),toDegrees(atan2(v-49,x-50)),false);
        }
    }
    private static void stopwatch(InstrumentCanvas ink,MeterMotion m) {
        var s=m.sample;
        ink.die(WATCH,18,0,64,60);
        for (int i=0;i<4;i++) {
            if(i==2) continue; // The seconds subdial occupies six o'clock.
            double a=PI*i/2;
            ink.lettering(Component.literal(s.legend(i*.25)),50+sin(a)*16.9,32.8-cos(a)*16.85,11.8,5.35,INK,false);
        }
        double f=m.measure();
        if (s.dial().source().equals("cycle") && s.point().capacity()>0 && s.panel().recipe().batch()!=null)
            f=bounded(s.physical(m.drive.progress()));
        double degrees=-90+360*f;
        double minor=s.point().unit().endsWith(".ticks")?f*s.point().capacity()/20:f*4;
        ink.pivot(50,44.23,-90+(minor-floor(minor))*360);
        ink.tile(49,43.93,5,.58,0xff441e06);
        ink.pop();
        needle(ink,50,32.8,10.4,degrees,false);
    }
    private static void gradations(InstrumentCanvas ink,MeterSample s,double x,double bottom,double height,
                                    int divisions,boolean left) {
        if (left) x=100-x;
        for(int j=0;j<=divisions*2;j++) {
            double y=bottom-height*j/(2*divisions);
            double tick=j%2==0?5.5:3.2;
            ink.tile(left?x-tick:x,y-.38,tick,.76,0xffe6c586);
            if(j%2==0) ink.lettering(Component.literal(s.legend(j/(2.*divisions))),
                    x+(left?-18:18),y,22,5.9,CREAM,false);
        }
    }
    private static void heat(InstrumentCanvas ink,MeterMotion m,boolean left) {
        if (left) ink.push(25,0,1,1);
        var s=m.sample;
        ink.die(THERMAL,20,0);
        if (m.drive.moving() && m.measure()>.45 && m.medium.style().shimmer()>0)
            for(int j=0;j<3;j++) {
                double t=(m.turn()+j/3.)%1;
                ink.shade(InstrumentSprite.HALO,13+2.4*sin(t*PI*2),31-t*27,19,13,
                        m.medium.colour(s.dial().accent()),m.medium.style().shimmer()*m.measure()*.34*sin(t*PI));
            }
        double y=50-m.measure()*44;
        int rgb=m.medium.colour(s.dial().accent());
        ink.tile(36.78,y,5.45,51-y,0xff000000|rgb);
        ink.tile(37.7,y,1.19,50.5-y,0xb7fff8ba);
        ink.die(BULB,33,44);
        ink.shade(InstrumentSprite.HALO,28,y-6,23,63-y,rgb,.4+.55*m.measure());
        ink.pivot(50.4,y,90);
        ink.die(MARKER,46.4,y-3.25,8,7);
        ink.pop();
        if (left) ink.pop();
        gradations(ink,s,55,50,44,5,left);
    }
    private static void tank(InstrumentCanvas ink,MeterMotion m,boolean left) {
        if (left) ink.push(29,0,1,1);
        var s=m.sample;
        ink.die(CYLINDER,13,0);
        MediumArt.glass(ink,m);
        if (Double.isFinite(s.limit())) {
            double top=53-44*bounded(s.physical(s.limit()));
            ink.tile(18.2,top-.38,34.6,.76,0xffffae31);
        }
        ink.die(VITRINE,13,0);
        if (left) ink.pop();
        gradations(ink,s,60,53,44,4,left);
    }
    private static void counter(InstrumentCanvas ink,MeterMotion m) {
        ink.die(COUNTER,2,4);
        long value=max(0,round(m.sample.amount())),prev=max(0,round(m.last()));
        int digits=max(5,max(Long.toString(value).length(),Long.toString(prev).length()));
        double dx=70./digits;
        long div=1;
        for(int i=digits-1;i>=0;i--) {
            double x=15+i*dx;
            ink.die(REEL,x,14,dx,26);
            long was=prev/div%10,now=value/div%10;
            FaceRegister.digit(ink,was,now,signum(value-prev),m.age(),x+dx*.5,27,dx*.8,11.2,CREAM);
            if (i>0) div*=10;
        }
        double angle=signum(value-prev)*m.age()*67.5;
        for(int j:new int[]{-1,1}) rotate(ink,GEAR,50+j*15.3,48.8,13.5,13.5,-angle*1.5);
        rotate(ink,GEAR,50,48.9,21,21,angle);
    }
    private static void history(InstrumentCanvas ink,MeterMotion m) {
        var s=m.sample;
        ink.die(InstrumentSprite.PAPER,1,4,98,52);
        var samples=s.panel().record();
        double dx=79./samples.size(),shift=m.drive.paperOffset();
        ink.managed(()->{
            double low=48,last=low-36*bounded(m.drive.previousCount()/s.high());
            for(int i=0;i<samples.size();i++) {
                double x=10+dx*(i+shift),y=low-36*samples.get(i)/s.high();
                if (i==0 && shift>0) line(ink,10,last,x,last,s.dial().accent());
                if (i>0 || shift>0) line(ink,x,last,x,y,s.dial().accent());
                line(ink,x,y,min(x+dx+.22,89),y,s.dial().accent());
                last=y;
            }
        });
        for(int j:new int[]{0,92}) ink.die(InstrumentSprite.DRUM,j,2,8,56);
        double nib=48-m.measure()*36;
        ink.die(InstrumentSprite.PEN,86.2,nib-3.1,12.6,6.2);
        ink.die(InstrumentSprite.HALO,82.4,nib-5.2,10.4,10.4);
    }
    private static void line(InstrumentCanvas ink,double x,double y,double x2,double y2,int color) {
        ink.rule(x,y,x2,y2,2.43,0x4eff6414);
        ink.rule(x,y,x2,y2,.97,0xff000000|color);
        ink.rule(x,y-.15,x2,y2-.15,.36,0xffffed9b);
    }
}
