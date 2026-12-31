package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static java.lang.Math.*;

import com.google.gson.JsonObject;

/** Light reflected from a working viewport in local die coordinates. The
 * incandescent surface is a finite rectangle, recessed behind a dark return.
 * Only the casting being worked on can receive this light. */
record RadiantGlass(int colour,double output,double falloff,double flicker,double aperture,boolean press) {
    static final RadiantGlass DEFAULT=new RadiantGlass(0xff7124,.88,15,.055,1,false);
    RadiantGlass patch(JsonObject o) {
        fields(o,"colour","output","falloff","flicker","aperture","press");
        return new RadiantGlass(ConsoleSkin.colour(o,"colour",colour),
                number(o,"output",0,1.6,output),number(o,"falloff",4,38,falloff),
                number(o,"flicker",0,.15,flicker),number(o,"aperture",.78,1.05,aperture),o.has("press")?flag(o,"press"):press);
    }

    record Light(RadiantGlass glass,double intensity,double cx,double cy,double rx,double ry,double jaw) {
        /** The closest point on the glowing pane sets range. Raised lips
         * intercept rays behind the jaw, and faces looking away see bounce only. */
        double strength(double x,double y,double z,double nx,double ny,double nz) {
            double dx=x-cx,dy=y-cy;
            double left=max(0,abs(dx)-rx),top=max(0,abs(dy)-ry),rise=(z-5)*.33;
            double d2=left*left+top*top+rise*rise;
            double radius=glass.falloff;
            double range=1/(1+d2/(radius*radius));
            double u=-copySign(left+rx*.12,dx),v=-copySign(top+ry*.20,dy);
            double facing=clamp((u*nx+v*ny-rise*nz)/sqrt(u*u+v*v+rise*rise),0,1);
            double exposure=.23+.93*facing+.055*max(0,nz);
            if (y>jaw && abs(dx)<rx+6) exposure*=.18+.45*clamp((z-11)*.12,0,1);
            if (top>8 && left>4) exposure*=.42;
            if (left>6 && abs(dy)<ry*.68) exposure*=.79;
            if (left>12 || top>12) exposure*=.38+.62*clamp((z-4)*.12,0,1);
            return clamp(intensity*range*exposure,0,1.3);
        }
        int tint(int rgb,double x,double y,double z,double nx,double ny,double nz) {
            double light=strength(x,y,z,nx,ny,nz);
            if(light<.006) return rgb;
            return (rgb & 0xff000000) | (add(rgb,16,light)<<16) | (add(rgb,8,light)<<8) | add(rgb,0,light);
        }
        private int add(int rgb,int shift,double amount) {
            int base=rgb>>shift&255;
            return min(255,base+(int)round((glass.colour>>shift&255)*amount*(.44+base/355.)));
        }
    }

    Light emit(boolean heating,double phase,double x,double y,double rx,double ry,double jaw) {
        if(!heating || output==0)return null;
        double variation=.68*sin(phase*PI*10)+.32*sin(phase*PI*22);
        return new Light(this,output*(1+flicker*variation),x,y,rx,ry,jaw);
    }
}
