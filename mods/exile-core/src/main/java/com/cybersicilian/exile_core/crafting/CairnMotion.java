package com.cybersicilian.exile_core.crafting;

import static java.lang.Math.*;

/** All times are in game ticks. These samples never advance or pay for a ritual. */
public final class CairnMotion {
    public static final int POUR_TICKS = 20, FLASH_TICKS = 5;
    private CairnMotion() {}

    /** Twelve attacks across the actual channel, including shorter linked casts. */
    static int beat(int tick, int duration) {
        if (tick<0 || tick>=duration) return -1;
        int slot=tick*12/duration;
        return tick==0 || slot!=(tick-1)*12/duration ? slot : -1;
    }

    public static float fill(long remaining, float partial, float from) {
        float t=Math.clamp(1-(remaining-partial)/POUR_TICKS,0f,1f);
        return from+(1-from)*t;
    }

    /** A ribbon of drops curls down to the rising meniscus, in blocks from its centre. */
    public static void drops(float progress, StarMotion.Lights lights) {
        for (int j=0;j<68;j++) {
            double t=(progress*1.32-j*.0148)/.32;
            if (t<=0 || t>=1) continue;
            lights.polar(j*1.73+t*2.1,.69*(1-t)+.025,.36*(1-t)+.065,.024*sin(PI*t));
        }
        for (int i=0;i<6;i++) {
            double t=(progress*2.8+i*.318)%1;
            lights.polar(i*2.4+progress*3,.043*sin(PI*t),.155*t,.024*sin(PI*t));
        }
    }

    /** Visual fork only. A successful weather change never spawns a damaging bolt. */
    public static void strike(double age, StarMotion.Lights lights) {
        if (age<0 || age>=FLASH_TICKS) return;
        double size=.032*(1-.7*age/FLASH_TICKS);
        int seed=30+(int)(age*.8);
        double x=0;
        for (int k=1;k<24;k++) {
            double next=.09*k+.265*sin(37.27*k+seed*71.31);
            StarMotion.bolt(lights,x,(k-1)*.29,(k-1)*.03,next,k*.29,k*.03,size);
            x=next;
            if (k!=3 && k!=10 && k!=15) continue;
            double bx=x, by=k*.29, bz=k*.03;
            for (int j=1;j<=6;j++) {
                double nx=bx+.28+.1*sin(13*j+seed), ny=by-.145*(1+cos(5.3*j+k));
                if (ny<.06) break;
                StarMotion.bolt(lights,bx,by,bz,nx,ny,bz+.12,size*.5);
                bx=nx; by=ny; bz+=.12;
            }
        }
    }
}
