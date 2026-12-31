package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.KNOB;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

/** The cut index belongs to the case. The ivory pointer belongs to the shaft.
 * An open brass chevron shows an uncommitted request without turning the knob. */
final class RotaryFace {
    private RotaryFace() {}

    static void selector(InstrumentCanvas ink,SwitchMotion h,double position,double pending) {
        var binding=h.binding;
        var hub=binding.spec().rotary();
        int n=binding.main().max();
        double x=hub.x(),y=hub.y();
        if(n<=6) {
            double start=hub.stop(binding,0),end=hub.stop(binding,n);
            ink.elevation(4.8);
            // Engrave the arc once. Stops follow the configured, possibly unequal spacing.
            int segments=max(6,(int)ceil(toDegrees(end-start)/9));
            for(int j=0;j<segments;j++) {
                double a=start+(end-start)*j/segments,b=start+(end-start)*(j+1)/segments;
                ink.rule(x+26*cos(a),y+23.5*sin(a),x+26*cos(b),y+23.5*sin(b),1.4,0xff352316);
                ink.rule(x+26*cos(a),y+23.5*sin(a),x+26*cos(b),y+23.5*sin(b),.61,0xffb78042);
            }
            double previous=-100;
            for(int j=0;j<=n;j++) {
                double a=hub.stop(binding,j),dx=cos(a),dy=sin(a);
                ink.elevation(RotaryDrive.SCALE_Z);
                ink.rule(x+22.2*dx,y+20.94*dy,x+29.7*dx,y+24.3*dy,2.54,0xff3d2614);
                ink.rule(x+22.7*dx,y+21.24*dy,x+29.2*dx,y+24.16*dy,1.28,0xffffd792);
                double lx=hub.labelX(a),ly=hub.labelY(a);
                // Do not overprint legends on a tightly spaced custom cam.
                if(!RotaryDrive.legible(lx,previous))continue;
                var mark=binding.spec().legend(j,n+1);
                String label=mark!=null?mark.mark():n<=2?"I".repeat(j+1):Integer.toString(j+1);
                int tint=mark!=null && mark.tint()>=0?0xff000000|mark.tint():CREAM;
                ink.text(label,lx,ly,15.2,ink instanceof CabinetInk gui && gui.compact()?10:8.2,tint);
                previous=lx;
            }
        } else {
            var t=binding.spec().travel();
            RackPlate.ticks(ink,x,y,26,hub.angle(t.initial())-90,t.reach()*hub.sweep(),min(n,28),4,CREAM);
        }
        if(pending>=0 && abs(pending-position)>.001) {
            double angle=toRadians(hub.angle(pending)-90);
            double dx=cos(angle),dy=sin(angle);
            double u=x+26*dx,v=y+23.5*dy;
            ink.elevation(7.1);
            for(int side:new int[]{-1,1})
                ink.rule(u-2*dx,v-2*dy,u+2*dx+side*3*dy,v+2*dy-side*3*dx,1.72,0xffffb135);
        }
        ink.pivot(x,y,hub.angle(position));
        double push=h.push(),top=SwitchJoints.selectorHeight(push);
        if(ink instanceof WorldInk w && w.close) {
            ink.mounted(KNOB,x-20.2,y-20.2,40.4,40.4,top-3.9);
            double back=w.depth();
            w.elevation(top);
            double high=w.depth();
            int bronze=w.shell.skin().trim();
            int base=shade(w.shell.skin().casting(),.47);
            w.mould.shoe(x-5.7,y-14.2,11.4,28.3,back+.06,high-.23,base,shade(bronze,.74));
            w.stockFace(x-4.36,y-13.11,8.72,25.9,high-.09,shade(base,1.42));
            w.solid(x-4.48,y-12.1,.81,23.6,high,shade(bronze,1.41),w.print);
            w.solid(x-2.46,y-13.1,4.92,12.94,high,0xffffe6b4,w.print);
            w.solid(x-2.37,y-13,1.08,12.88,high+.12,0xfffff9d6,w.print);
            for(int j=0;j<3;j++) {
                w.solid(x-3.45,y+2.4+3*j,6.9,1.75,high,0xff190f0b,w.light);
                w.solid(x-3.45,y+3.94+3*j,6.9,.51,high+.1,shade(bronze,.8),w.print);
            }
        } else {
            ink.mounted(KNOB,x-20.2,y-20.2,40.4,40.4,top);
            if(!(ink instanceof WorldInk))paddle(ink,x,y,push);
        }
        ink.pop();
    }

    private static void paddle(InstrumentCanvas ink,double x,double y,double push) {
        double drop=.68*push;
        ink.tile(x-5.95,y-14.45+drop,12.6,29.1,0xff130e0a);
        ink.tile(x-5.7,y-14.2+drop,11.4,28.3,0xff836c5a);
        ink.tile(x-4.36,y-13.11+drop,8.72,25.9,0xff46372d);
        ink.tile(x-5.7,y-12.2+drop,1.18,23.1,0xffc7a67f);
        ink.tile(x-5.7,y-14.2+drop,11.4,1,0xffe0c6a2);
        ink.tile(x-2.46,y-13.1+drop,4.92,12.94,0xffffe6b4);
        for(int j=0;j<3;j++) {
            ink.tile(x-3.45,y+2.4+drop+3*j,6.9,1.75,0xff211611);
            ink.tile(x-3.45,y+3.94+drop+3*j,6.9,.51,0xffa18a6c);
        }
    }
}
