package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

/** A real latch, separate finger pressure and the guard each have their own rest position. */
final class SwitchMotion {
    private final InstrumentMotion motion;
    private final Part latch;
    private final InstrumentResponse[] axes;
    private final InstrumentResponse finger,guard;
    private final double resistance;
    private final SwitchJoints.Pendant pendant;
    private double keyAngle;
    private long closes,pressAt,guardAt;
    private boolean pressed;
    private int active,previous;
    SwitchBinding binding;

    SwitchMotion(InstrumentMotion motion,SwitchBinding binding) {
        this.binding=binding;
        this.motion=motion;
        var spec=binding.spec();
        previous=binding.main().value();
        latch=spec.part(false);
        Material material=spec.material(motion.material(latch));
        resistance=material.resistance();
        pendant=spec.shape()==Shape.KEY_SWITCH?new SwitchJoints.Pendant():null;
        finger=new InstrumentResponse(spec.part(true),material,0);
        guard=new InstrumentResponse(latch,material,0);
        axes=new InstrumentResponse[binding.axes().size()];
        for (int i=0;i<axes.length;i++) axes[i]=new InstrumentResponse(latch,material,position(binding,i));
        if (pendant!=null) keyAngle=SwitchJoints.key(tilt()).angle();
    }

    private static double position(SwitchBinding b,int i) { return b.position(i,b.axes().get(i).value()); }
    void observe(SwitchBinding next,long now,boolean audible) {
        boolean changed=false;
        for (int i=0;i<axes.length;i++) {
            if (binding.axes().get(i).value()!=next.axes().get(i).value()) changed=true;
            axes[i].to(position(next,i));
        }
        if (binding.main().value()!=next.main().value()) previous=binding.main().value();
        binding=next;
        if (!changed) return;
        if (next.spec().shape()==Shape.RESET && !next.enabled()) cover(false,now);
        if (pressed) release();
        if (audible && !next.spec().silent() && (next.spec().target()<0 || !next.enabled()))
            motion.sound(latch,next.spec().event(),next.spec().sound(),now);
    }

    void advance(double dt,long now) {
        for (var axis:axes) axis.advance(dt);
        if (closes!=0 && now>=closes) cover(false,now);
        if (pressed && now-pressAt>5000) release();
        finger.advance(dt);
        if (!pressed && now-pressAt>=Math.clamp(binding.spec().returnMs()/3,55,125)) finger.to(0);
        if (binding.spec().shape()==Shape.RESET) {
            guard.advance(min(.75,max(0,now-guardAt)*.001));
            guardAt=now;
        }
        if (pendant!=null) {
            double angle=SwitchJoints.key(tilt()).angle();
            pendant.step(angle-keyAngle,dt,finger.material.weight(),finger.material.damping());
            keyAngle=angle;
        }
    }

    void press(int sub,long now) {
        active=sub;
        pressed=true;
        pressAt=now;
        finger.x=max(.23,finger.x);
        finger.to(1);
        if (!binding.spec().silent()) motion.sound(latch,Event.PRESS,now);
    }
    void release() { pressed=false; }
    int previous() { return previous; }
    double roll() {
        double before=binding.position(0,previous);
        double delta=axes[0].target-before;
        return abs(delta)<1e-6?1:InstrumentResponse.bounded((axes[0].x-before)/delta);
    }
    void cover(boolean show,long now) {
        guardAt=now;
        closes=show?now+binding.spec().guardMs():0;
        guard.to(show?1:0);
        if (show && !binding.spec().silent()) motion.sound(latch,Event.RELEASE,now);
    }
    boolean armed(long now) { return closes>now; }
    double lid() { return InstrumentResponse.bounded(guard.x); }
    double resistance() { return resistance; }
    int active() { return active; }
    double push() { return clamp(finger.x,0,1.06)*(.99-.16*resistance); }
    double value(int i) { return axes[i].x; }
    double stroke() {
        return InstrumentResponse.bounded(motion.progress());
    }

    double tilt() {
        return SwitchArt.seat(this,0)+(binding.main().value()==0?1:-1)*push()*.075;
    }
    double swing() { return pendant==null?0:pendant.degrees(); }
}
