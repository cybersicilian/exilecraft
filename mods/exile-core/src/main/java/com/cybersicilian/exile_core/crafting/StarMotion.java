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
    BATTLE(0xffed1046) {
        // Three scything blades close on the axis, throwing out a shower of embers at impact.
        public void draw(double t, Lights lights) {
            double phase=fract(t/1.5);
            double clash=pow(.5+.5*cos(TAU*phase),6);
            for (int i=0;i<3;i++) {
                double a=TAU*(i/3.+t/3)+.43*sin(TAU*phase);
                for (int j=0;j<=16;j++) {
                    double u=j/16., edge=sin(PI*u);
                    double r=1.22-.94*u*u-.27*clash;
                    double y=.51+1.19*u-.21*clash;
                    lights.polar(a+u*.92,y,r,.06-.021*u);
                    if (j>0 && j<16) lights.polar(a+u*.92,y-.09*edge,r-.18*edge,.046);
                }
                for (int j=0;j<8;j++) {
                    double u=min(1,phase*(2.1+.12*j));
                    lights.polar(a+j*.25,1.46+.42*sin(PI*u)-.86*u*u,.04+1.22*u,.074*(1-u));
                }
            }
        }
    },
    PEACE(0xff4cff97) {
        // A six-petalled lotus opens slowly as seeds float up through its centre.
        public void draw(double t, Lights lights) {
            double bloom=.5-.5*cos(TAU*t/6);
            for (int i=0;i<6;i++) {
                double a=TAU*(i/6.+t/12);
                for (int j=0;j<18;j++) {
                    double u=.5-.5*cos(TAU*j/18);
                    double r=.16+u*(.51+.61*bloom);
                    double y=.64+u*(1.18-.73*bloom)+.12*sin(PI*u);
                    lights.polar(a+.39*sin(TAU*j/18),y,r,.044+.012*u);
                }
                double u=fract(t/3+i/6.);
                lights.polar(a+u*PI,1+u,.2+.11*sin(u*PI),.076*sin(PI*u));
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

    /** Short, forked flashes crawl from alternating horns to the seal or the beam.
     * Hold the joints for two to three ticks so the shape reads even at high frame rates. */
    public static void crackle(double t, boolean beam, Lights lights) {
        int step=(int)floor(t*8);
        double fade=1-.5*fract(t*8);
        for (int i=0;i<(step%3==0 ? 2 : 1);i++) {
            double a=PI/4+(step/2+2*i)*PI/2, x=cos(a), z=sin(a);
            double start=sqrt(2)*(24-4.625)/16;
            double px=x*start, py=.3125, pz=z*start;
            double end=beam ? JOIN : 1.15;
            for (int j=1;j<=10;j++) {
                double u=j*.1, envelope=sin(PI*u);
                double seed=step*71.31+i*33.1+j*37.27;
                double r=start*(1-u)+envelope*(.29+.16*cos(seed));
                double side=envelope*(.27*sin(seed*5.3)+.18*cos(13*u));
                double nx=x*r-z*side, nz=z*r+x*side;
                double ny=.3125+(end-.3125)*u+envelope*(.21+.13*sin(seed));
                bolt(lights,px,py,pz,nx,ny,nz,.029*fade);
                if (j==3 || j==7) {
                    double sign=j==3 ? 1 : -1;
                    double bx=nx-z*.29*sign, bz=nz+x*.29*sign;
                    bolt(lights,nx,ny,nz,bx,ny+.12,bz,.022*fade);
                    bolt(lights,bx,ny+.12,bz,bx-.17*x,ny+.32,bz-.17*z,.017*fade);
                }
                px=nx; py=ny; pz=nz;
            }
        }
    }

    private static void bolt(Lights lights,double x,double y,double z,double ex,double ey,double ez,double size) {
        double dx=ex-x,dy=ey-y,dz=ez-z;
        int n=(int)ceil(sqrt(dx*dx+dy*dy+dz*dz)/.042);
        for (int k=0;k<n;k++) lights.at(x+dx*k/n,y+dy*k/n,z+dz*k/n,size);
    }

    /** Four horn tips at 4.625/16 from their outer edges, 21/16 above the altar floor. */
    public static final double JOIN = 2.42;
    public static void horns(double t, Lights lights) {
        for (int i=0;i<4;i++) {
            double a=PI/4+i*PI/2;
            for (int j=0;j<=34;j++) {
                double u=j/34.;
                double r=sqrt(2)*(24-4.625)/16*(1-smooth(u));
                double turn=.24*sin(PI*u)*sin(t*PI+i*PI/2);
                double pulse=pow(.5+.5*cos(TAU*(u*2-t)),5);
                lights.polar(a+turn,.3125+(JOIN-.3125)*u,r,.034+.03*pulse);
            }
        }
    }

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
