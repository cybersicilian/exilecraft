package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.google.gson.JsonObject;

/** Dimensionless motion sampled against a real interval. An expired or absent
 * interval never begins a second cycle. Holds use an explicitly parked fraction. */
record WorkStroke(int limit,double approach,double bottom,double lift,double clear,double leave,double ramp) {
    static final WorkStroke PRESS=new WorkStroke(100,.27,.43,.51,.64,.79,.16);
    static final WorkStroke SCREEN=new WorkStroke(72000,0,.36,.46,.64,.78,.13);

    static WorkStroke read(JsonObject o,boolean press) {
        var defaults=press?PRESS:SCREEN;
        if (!o.has("stroke")) return defaults;
        var data=object(o,"stroke");
        if (press) fields(data,"ticks","approach","bottom","lift","clear","leave","ramp");
        else fields(data,"ramp");
        var next=new WorkStroke(data.has("ticks")?integer(data,"ticks",4,72000):defaults.limit,
                number(data,"approach",0,.7,defaults.approach),
                number(data,"bottom",.05,.8,defaults.bottom),
                number(data,"lift",.1,.85,defaults.lift),
                number(data,"clear",.15,.94,defaults.clear),
                number(data,"leave",.2,.98,defaults.leave),
                number(data,"ramp",0,.45,defaults.ramp));
        check(next.approach<next.bottom && next.bottom<=next.lift && next.lift<next.clear
                && next.clear<next.leave,"Charge, compression, return and release must be ordered");
        return next;
    }

    double at(long start,int period,long now,double partial) {
        if (period<=0 || start<0 || start>now || !Double.isFinite(partial)) return 1;
        return clamp((now-start+clamp(partial,0,1))/min(period,limit),0,1);
    }

    /** Linear central travel and equal, constant-acceleration entrance/exit ramps.
     * No modulo wall time. Full turns and parked endpoints stay coincident. */
    double travel(double position) {
        double x=clamp(position,0,1);
        if (ramp==0) return x;
        if (x<ramp) return .5*x*x/(ramp*(1-ramp));
        if (x>1-ramp) return 1-.5*(1-x)*(1-x)/(ramp*(1-ramp));
        return (x-ramp*.5)/(1-ramp);
    }

    double progress(double at,double begin,double end) {
        return at<=begin?0:at>=end?1:travel((at-begin)/(end-begin));
    }

    /** Fraction of a full crank revolution. Cosine displacement is applied once by DrivenPose. */
    double turn(double at) {
        if (at<=approach) return 0;
        if (at<bottom) return .5*progress(at,approach,bottom);
        if (at<=lift) return .5;
        if (at<clear) return .5+.5*progress(at,lift,clear);
        return 1;
    }

    double heat(double at) {
        return progress(at,approach,bottom)*(1-progress(at,lift,leave));
    }

    /** Ease into the exit rollers and arrive at the stock stop with zero speed. */
    double transfer(double at) {
        return progress(at,clear,1);
    }
}
