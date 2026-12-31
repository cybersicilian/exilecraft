package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

/** Local dimensions in the 100 by 60 working recess. Seats and pivots belong to the frame.
 * A flap rotates about an axle parallel to the face. The two projections use its same end point. */
final class SwitchJoints {
    private SwitchJoints() {}
    static double crankHeight(double push) { return 14.4-1.35*push; }
    static double gateHeight(double push) { return 10-1.2*push; }
    static double startHeight(double push) { return 14.4-6.15*push; }
    static double stopHeight(double push) { return 20.8-8.2*push; }
    /** Both lamp centres are drilled in the fitting sheet. The mushroom has
     * a narrow raised sleeve that clears its shoulder even at full travel. */
    record Pilot(double x,double y,double radius,double glass,double base,double depth) {}
    static final Pilot START_LENS=new Pilot(77.4,30,7.14,5.6,3,5.75);
    static final Pilot STOP_LENS=new Pilot(79.5,33.4,4.38,3.71,5,13.7);

    static double selectorHeight(double push) { return 14.8-1.65*push; }
    static final double PITCH=32, AXLE=46.5, HINGE=16.3, TIP=32.6;
    static final double BARREL_X=35, BARREL_Y=25, KEY_LENGTH=21;
    static final double RIM_X=42, RIM_Y=30, RIM_RADIUS=27.4, CRANK_RADIUS=19.4;

    record Flap(double y,double z) {
        static Flap about(double pivot,double arm,double angle) {
            return new Flap(pivot+arm*cos(angle),abs(arm)*sin(angle));
        }
    }
    static Flap knife(double open) {
        return Flap.about(AXLE,-37,toRadians(70)*clamp(open,0,1));
    }
    static Flap guard(double open) {
        return Flap.about(HINGE,TIP,toRadians(113)*clamp(open,0,1));
    }

    // Figures occupy the outer rails. Allow for the parallax between their plane and the grip.
    static final double ARROW_X=9.3, ARROW_Y=29, ARROW_W=10.1, KNOB_R=10.2, KNOB_Z=13.4;
    static final double GRIP_X=42, GRIP_HALF=27.5, SYMBOL_X=85;
    static final double THROW_X=56, THROW_LENGTH=25, THROW_R=4.25;
    record Stem(double x,double y,double knobX,double knobY) {}
    static Stem reverser(double position,double press) {
        double f=clamp(position,0,1);
        double x=27.5+45*f;
        double a=toRadians(12.5*(1-2*f));
        double length=34.9;
        double y=49-clamp(press,0,1)*1.1-2.1*sin(f*PI);
        return new Stem(x,y,x+sin(a)*length,y-cos(a)*length);
    }
    record Key(double angle,double eyeX,double eyeY) {}
    static Key key(double value) {
        double angle=toRadians(-19+40*clamp(value,0,1));
        return new Key(angle,BARREL_X+KEY_LENGTH*cos(angle),BARREL_Y+KEY_LENGTH*sin(angle));
    }

    record Linkage(double angle,double pinX,double pinY) {}
    static Linkage crank(double turn) {
        double a=2*PI*turn;
        return new Linkage(a,RIM_X+CRANK_RADIUS*cos(a),RIM_Y+CRANK_RADIUS*sin(a));
    }

    /** Each link has fixed length. A stroke pays out chain through a guide behind the bush. */
    static final double GUIDE=10.4, PITCH_LINK=4.25, LINK_HEIGHT=7.45;
    static double pull(double pressure) { return 25.5+9*clamp(pressure,0,1); }
    static double link(double bottom,int n) { return bottom-1.55-n*PITCH_LINK; }

    /** A dangling ring has its own inertia. Only a real key rotation or tactile contact
     * excites it. A stationary key is exactly at rest, even if the screen runs for hours. */
    static final class Pendant {
        private double angle,velocity;
        double degrees() { return toDegrees(angle); }
        void step(double rotation,double dt,double response,double damping) {
            if (dt<=0) return;
            velocity-=rotation*9;
            if (abs(angle)+abs(velocity)<1e-4) { angle=velocity=0;return; }
            double frequency=17/sqrt(response);
            for (double left=min(dt,.5);left>0;) {
                double d=min(left,1.0/150);
                velocity-=(frequency*frequency*sin(angle)+(4.5+2.5*damping)*velocity)*d;
                angle=clamp(angle+velocity*d,-.35,.35);
                left-=d;
            }
        }
    }
}
