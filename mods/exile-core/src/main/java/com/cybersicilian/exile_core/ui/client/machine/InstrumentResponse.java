package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

/** Damped needle, linear slide and detent share a travel definition and a bounded integration step. */
final class InstrumentResponse {
    private static final double EPSILON=1e-5;
    static double bounded(double v) { return Double.isFinite(v)?clamp(v,0,1):0; }
    static double smooth(double v) { v=bounded(v);return v*v*(3-2*v); }

    final Part part;
    final Material material;
    double x, start, target, velocity, elapsed;

    InstrumentResponse(Part part,Material material,double initial) {
        this.part=part;
        this.material=material;
        x=start=target=initial;
    }
    void to(double position) {
        if (abs(position-target)<EPSILON) return;
        elapsed=0;
        start=x;
        target=position;
    }
    void advance(double dt) {
        if (x==target && velocity==0) return;
        var t=part.travel();
        double duration=t.ms()*.001*material.weight();
        elapsed+=dt;
        double f=bounded(elapsed/duration);
        if (t.ease()==Easing.SPRING) {
            double omega=5.5/duration;
            for(double left=dt;left>0;) {
                double step=min(left,.2/omega);
                velocity+=(omega*omega*(target-x)-2*material.damping()*omega*velocity)*step;
                x+=step*velocity;
                left-=step;
            }
            if (abs(x-target)<.0004 && abs(velocity)<.002 || elapsed>=duration*5) { x=target;velocity=0; }
        } else {
            double d=material.resistance();
            double a=switch(t.ease()) {
                case SMOOTH -> smooth(f);
                case DETENT -> f<d ? .21*smooth(f/d) : .21+.79*smooth((f-d)/(1-d));
                default -> f;
            };
            x=f>=1?target:start+(target-start)*a;
        }
    }
}
