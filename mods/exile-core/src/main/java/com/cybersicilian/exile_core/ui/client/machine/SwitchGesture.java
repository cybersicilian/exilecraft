package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Plane;
import java.util.ArrayList;
import java.util.List;

/** Direct actions, wheel steps and keyboard detents all map through the same bounded setting. */
record SwitchGesture(SwitchMotion handle, Plane plane, int axis,int sub,Area box) {
    static List<SwitchGesture> regions(SwitchMotion handle,Plane plane) {
        var b=handle.binding;
        int n=switch(b.spec().shape()) {
            case MIXTURE -> 3;
            case LIMITS, JOG -> 2;
            case THUMBWHEELS -> digits(b.main().max());
            case MODE_BANK -> b.main().max()+1;
            default -> 1;
        };
        var result=new ArrayList<SwitchGesture>(n);
        for (int i=0;i<n;i++) {
            boolean paired=b.spec().shape()==Shape.LIMITS;
            int axis=b.axes().size()>1?i:0;
            var box=n==1?plane.tile():paired?plane.box(0,i*30,100,30):plane.box(100.*i/n,0,100./n,60);
            result.add(new SwitchGesture(handle,plane,axis,i,box));
        }
        return result;
    }
    static int digits(int max) { return Math.max(3,Integer.toString(max).length()); }
    SwitchBinding.Axis channel() { return handle.binding.axes().get(axis); }
    Shape shape() { return handle.binding.spec().shape(); }
    int multiplier() { return (int)pow(10,digits(channel().max())-sub-1); }
    int step(boolean coarse) {
        var spec=handle.binding.spec();
        if (shape()==Shape.THUMBWHEELS) return multiplier();
        return coarse?spec.coarse():spec.step();
    }
    int bump(int direction,boolean coarse) { return handle.binding.step(axis,step(coarse)*direction); }
    int activate(boolean other,boolean coarse) {
        return switch(shape()) {
            case MODE_BANK -> sub;
            case JOG -> bump((sub==0?-1:1)*(other?-1:1),coarse);
            default -> bump(other?-1:1,coarse);
        };
    }
    double angle(double x,double y) {
        var hub=handle.binding.spec().rotary();
        return hub==null?Double.NaN:hub.pointer(plane.x(x),plane.y(y));
    }
    int target(double x0,double y0,double x,double y,boolean other,boolean coarse,double sweep) {
        var binding=handle.binding;
        double u=plane.x(x),v=plane.y(y),startX=plane.x(x0),startY=plane.y(y0);
        double dx=u-startX,dy=v-startY;
        boolean moved=hypot(dx,dy)>2+2*handle.resistance();
        int now=channel().value();
        if (shape()==Shape.THUMBWHEELS) return bump(other || (moved?dy>0:v>=30)?-1:1,coarse);
        if (shape()==Shape.JOG || shape()==Shape.MODE_BANK) return activate(other,coarse);
        var rotary=binding.spec().rotary();
        if(rotary!=null) {
            moved|=abs(sweep)>.082+.085*handle.resistance();
            if(shape()==Shape.SELECTOR && !other && !moved) {
                int choice=rotary.marked(binding,u,v);
                if(choice>=0)return choice;
            }
            if(rotary.fineSteps()>0 && rotary.radius(startX,startY)>16)coarse=true;
        }
        if (other) return bump(-1,coarse);
        if (shape()==Shape.FEED_RATE || shape()==Shape.LIMITS) return onTrack((u-10)/80);
        if (shape()==Shape.MIXTURE) return onTrack((52-v)/44);
        if (shape()==Shape.THROTTLE) return onTrack(atan2(u-50,51-v)/toRadians(146)+.5);
        if (shape()==Shape.REVERSER) return moved?binding.closest(axis,(u-27.5)/45):1-now;
        if (!moved || channel().moment() || binding.spec().target()>=0) return activate(false,coarse);
        if(rotary!=null)return rotary.adjust(this,startX,startY,dx,dy,sweep,coarse);
        double distance=switch(shape()) {
            case TOGGLE -> binding.spec().onIndex()==1?-dy:dy;
            case SLIDE_GATE -> -dx;
            case KEY_SWITCH -> dx;
            default -> dy;
        };
        if (abs(distance)<3+5*handle.resistance()) return now;
        return binding.limit(axis,now+(distance>0?1:-1));
    }

    private int onTrack(double fraction) {
        var b=handle.binding;
        var travel=b.spec().travel();
        int detent=b.closest(axis,clamp((fraction-travel.initial())/travel.reach(),0,1));
        int step=b.spec().step();
        if (step==1 || detent==channel().max()) return detent;
        return b.limit(axis,round((float)detent/step)*step);
    }
}
