package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

/** One transform for the painted part, its hangers and its connecting-rod pin. Coordinates are in the drive bay. */
record InstrumentPose(double x, double y, double w, double h, double cx, double cy, double angle) {
    record Point(double x, double y) {}

    Point point(double u, double v) {
        double radians=toRadians(angle), a=x+w*u-cx, b=y+h*v-cy;
        return new Point(cx+cos(radians)*a-sin(radians)*b, cy+sin(radians)*a+cos(radians)*b);
    }

    /** Undo rotation about the real hinge, then normalize the translated,
     * telescoping or shaken die, including any eccentric pivot. */
    Point local(double px,double py) {
        double radians=toRadians(angle),a=px-cx,b=py-cy;
        return new Point((cx+cos(radians)*a+sin(radians)*b-x)/w,
                (cy-sin(radians)*a+cos(radians)*b-y)/h);
    }

    static InstrumentPose of(Layer l,double phase) {
        var a=l.area();
        double x=a.x(),y=a.y(),w=a.w(),h=a.h();
        double t=phase-floor(phase), wave=sin(t*2*PI), amount=0, angle=l.rotation();
        switch (l.motion()) {
            case TURN -> angle+=t*l.angle();
            case SWING -> angle+=wave*l.angle();
            case SLIDE -> amount=wave;
            case LIFT -> amount=(1-cos(t*2*PI))*.5;
            case STRIKE -> {
                // The cam raises slowly. The hammer falls freely for the final fifth of a stroke.
                amount=t<.8 ? sin(t*PI/.8/2) : 1-pow((t-.8)*5,2);
                angle+=l.angle()*amount;
            }
            case STAMP -> amount=t<.72?pow(t/.72,3):1-(t-.72)/.28;
            case EXTEND -> {
                double d=l.y()*(1-cos(t*2*PI))*.5;
                y-=d*l.oy(); h+=d;
            }
            case SHAKE -> {
                amount=wave;
                angle+=wave*l.angle();
                y-=abs(sin(t*4*PI))*l.bounce();
            }
            case HEAT -> y-=wave*1.2;
            case PULSE -> {
                double f=1+.18*wave;
                x+=w*(1-f)*.5; y+=h*(1-f)*.5; w*=f; h*=f;
            }
            case FIXED, FALL, IMPACT -> {}
        }
        x+=amount*l.x(); y+=amount*l.y();
        double cx=l.hinge()==null ? x+w*l.ox() : l.hinge().x();
        double cy=l.hinge()==null ? y+h*l.oy() : l.hinge().y();
        return new InstrumentPose(x,y,w,h,cx,cy,angle);
    }
}
