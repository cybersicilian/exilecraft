package com.cybersicilian.exile_core.crafting;

import static java.lang.Math.*;

/** A star rite's sky colour and its moving lights, in blocks above the basin.
 * The game clock repeats after twelve seconds. No particles or random state to synchronize. */
public enum StarMotion {
    GOLD(0xffffcf78) {
        public void draw(double t, Lights lights) {}
    },
    HASTE(0xffff9825) {
        // Ratchet a toothed wheel forward in eight steps per turn.
        public void draw(double t, Lights lights) {
            double beat = t*4;
            double turn = (floor(beat)+smooth(min(1,fract(beat)*2)))*PI/4;
            double y = 1.10+.12*cos(TAU*beat);
            for (int i=0; i<48; i++) {
                double a = turn+TAU*i/48;
                boolean tooth = i%6<3;
                lights.polar(a,y,tooth ? 1.03 : .82,.067);
                if (i%6==1) {
                    lights.polar(a,y,.69,.05);
                    lights.polar(a,y,.49,.045);
                }
            }
        }
    },
    SPEED(0xff28e8ff) {
        // Twin comets bank around one another, their tails narrowing behind them.
        public void draw(double t, Lights lights) {
            for (int i=0; i<28; i++) {
                double a = t*TAU-i*.095;
                double y = 1.12+.42*sin(2*a);
                double size = .11-i*.0034;
                lights.polar(a,y,1.04,size);
                lights.polar(a+PI,2.24-y,1.04,size);
            }
        }
    },
    LEAP(0xff93ff45) {
        // Four ascending chevrons spring up from the corners and fade at the apex.
        public void draw(double t, Lights lights) {
            for (int i=0; i<4; i++) {
                double u = fract(t/1.5+(i%2)*.5);
                double a = PI*(i+.5)/2;
                double y = .59+1.35*u*(2-u);
                for (int j=-4; j<=4; j++)
                    lights.polar(a+j*.096,y-.083*abs(j),.89,.072*sin(PI*u));
            }
        }
    },
    GUARD(0xff9274ff) {
        // Six interlocking sides of a slowly turning ward, with pulsing corner pillars.
        public void draw(double t, Lights lights) {
            for (int i=0; i<6; i++) {
                double a = TAU*(i/6.0+t/12);
                double r = .95+.06*cos(PI*t);
                double x = r*cos(a), z = r*sin(a);
                for (int j=0; j<7; j++) {
                    double u = j/7.;
                    double dx = x+(r*cos(a+PI/3)-x)*u, dz = z+(r*sin(a+PI/3)-z)*u;
                    lights.at(dx,.76,dz,.046);
                    lights.at(dx,1.4,dz,.046);
                }
                for (int j=1; j<5; j++) lights.at(x,.76+j*.128,z,.06);
            }
        }
    },
    MIGHT(0xffff3b2c) {
        // A plunging hammer blow sends eight arcing spokes out from the star.
        public void draw(double t, Lights lights) {
            double beat = fract(t/1.5);
            for (int i=0; i<8; i++) {
                double a = i*PI/4;
                for (int j=0; j<8; j++) {
                    double u = fract(beat-j*.033);
                    double fall = min(1,u*4);
                    double burst = max(0,(u-.25)/.75);
                    double y = .55+1.28*(1-fall*fall)+.79*sin(PI*burst);
                    lights.polar(a,y,.29+burst*1.05,(.088-.006*j)*(1-burst*burst));
                }
            }
        }
    },
    RENEWAL(0xffff66aa) {
        // Two heart outlines turn around the stem and beat twice in quick succession.
        public void draw(double t, Lights lights) {
            double u = fract(t/1.5);
            double size = .024+.006*(pulse(u,.22)+.65*pulse(u,.44));
            for (int i=0; i<2; i++) {
                double a = PI*i+t*PI/3;
                for (int j=0; j<36; j++) {
                    double b = TAU*j/36, s = sin(b);
                    double x = size*16*s*s*s;
                    double y = size*(13*cos(b)-5*cos(2*b)-2*cos(3*b)-cos(4*b));
                    lights.at(.8*cos(a)-x*sin(a),1.3+y,.8*sin(a)+x*cos(a),.047);
                }
            }
        }
    };

    public final int color;
    StarMotion(int color) { this.color=color; }

    @FunctionalInterface
    public interface Lights {
        void at(double x, double y, double z, double halfSize);
        default void polar(double a, double y, double r, double halfSize) {
            at(r*cos(a),y,r*sin(a),halfSize);
        }
    }

    public abstract void draw(double seconds, Lights lights);

    private static double fract(double x) { return x-floor(x); }
    private static double smooth(double x) { return x*x*(3-2*x); }
    private static double pulse(double t, double at) { return max(0,1-abs(t-at)*11); }
}
