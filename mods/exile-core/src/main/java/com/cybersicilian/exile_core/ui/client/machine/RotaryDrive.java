package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import com.google.gson.JsonObject;

/** One pivot and one calibrated arc for the spindle, engraved stops and hand.
 * Degrees increase clockwise on the face. Zero degrees points up. */
record RotaryDrive(double x,double y,double zero,double sweep,int fineSteps) {
    static final double CENTRE=5;
    static final double SCALE_Z=5.65;
    // The grip and crown are in front of the engravings. The extra shoulder
    // includes the knurl and tapered edge at the back of the turning cap.
    static final double RIM=18;
    static final double SELECTOR_Y=37.2;
    static final double VALVE_Y=28.7;

    static RotaryDrive parse(JsonObject o,Shape shape) {
        check(!o.has("sweep") || shape.turn(),"Only rotary fittings have an angular sweep");
        check(!o.has("fine_steps") || shape==Shape.FINE_TUNE,"Fine divisions need a concentric knob");
        return switch(shape) {
            case SELECTOR -> centred(SELECTOR_Y,number(o,"sweep",82,136,120),0);
            case FINE_TUNE -> centred(30,number(o,"sweep",180,292,270),
                    o.has("fine_steps")?integer(o,"fine_steps",4,128):12);
            case VALVE -> new RotaryDrive(50,VALVE_Y,0,number(o,"sweep",135,1440,660),0);
            default -> null;
        };
    }
    private static RotaryDrive centred(double y,double sweep,int fine) {
        return new RotaryDrive(50,y,-sweep*.5,sweep,fine);
    }

    double angle(double seat) { return zero+sweep*seat; }
    double radius(double u,double v) { return hypot(u-x,v-y); }
    double pointer(double u,double v) {
        return radius(u,v)<CENTRE?Double.NaN:atan2(v-y,u-x);
    }
    double graduated(SwitchBinding b,int axis,int value) {
        var t=b.spec().travel();
        return clamp(t.initial()+t.reach()*b.position(axis,value),0,1);
    }
    double stop(SwitchBinding b,int index) { return toRadians(angle(graduated(b,0,index))-90); }

    double labelX(double a) { return x+43.5*cos(a); }
    double labelY(double a) { return 20.7+13*sin(a); }
    static boolean legible(double lx,double previous) { return lx-previous>=16; }

    /** A tap inside the central grip cycles as before. Only a clear hit on an
     * individual index cut has an absolute setting. Dense scales use the wheel. */
    int marked(SwitchBinding b,double u,double v) {
        int count=b.main().max()+1;
        if(count>7 || radius(u,v)<RIM)return -1;
        int choice=-1;
        double best=4.85,previous=-100;
        for(int i=0;i<count;i++) {
            double a=stop(b,i),lx=labelX(a);
            if(legible(lx,previous)) {
                if(abs(u-lx)<=7.8 && abs(v-labelY(a))<=5.1)return i;
                previous=lx;
            }
            double d=hypot(u-x-26*cos(a),v-y-23.5*sin(a));
            if(d<best) { best=d;choice=i; }
        }
        return choice;
    }

    /** Sample across the wrap, but never invent half a turn on crossing the axle. */
    static double advance(double previous,double next,double total) {
        return Double.isFinite(previous) && Double.isFinite(next)
                ?clamp(total+IEEEremainder(next-previous,2*PI),-32*PI,32*PI):total;
    }

    /** The outer ring and valve cover their physical ranges. The inner thumb
     * adjuster moves the configured small step per click, even for huge stores. */
    int adjust(SwitchGesture g,double startX,double startY,double dx,double dy,
               double radians,boolean coarse) {
        var b=g.handle().binding;
        var tr=b.spec().travel();
        int i=g.axis(),now=g.channel().value();
        double start=radius(startX,startY);
        // A pull from the axle has no defined initial angle. Allow a straight
        // stroke as the accessible alternative, without a discontinuity at ±π.
        double delta=start<CENTRE?(dx-dy)/70.:toDegrees(radians)/sweep;
        if(fineSteps>0 && start<=16) {
            int clicks=nearest(start<CENTRE?(dx-dy)/5:radians*fineSteps/(2*PI));
            return b.limit(i,now+clicks*g.step(coarse));
        }
        double target=(graduated(b,i,now)+delta-tr.initial())/tr.reach();
        // At exactly half a step the detent catches in the direction of travel.
        // A turn sampled either side of the atan2 seam must land the same way.
        int next=b.closest(i,clamp(target+signum(delta)*1e-12,0,1));
        if(!g.channel().numeric())return next;
        int step=g.step(coarse || fineSteps>0);
        if(next==0 || next==g.channel().max() || step==1)return next;
        return b.limit(i,now+nearest((next-now)/(double)step)*step);
    }

    private static int nearest(double steps) {
        return (int)copySign(round(abs(steps)+1e-12),steps);
    }
}
