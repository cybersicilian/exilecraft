package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;

/** Recessed paths under the instruments. The two ends of each shared conductor
 * are generated in the same local coordinates, even across opposing case edges. */
final class DisplayCircuit {
    private DisplayCircuit() {}
    private static final double[] PASS={91,111,131,247,267,287};

    static int metal(Era era) {
        return switch(era) {
            case HEARTH -> 0xffa2703d;
            case MILL -> 0xffd09746;
            case FOUNDRY -> 0xffad6840;
            case STAR -> 0xffcba471;
        };
    }

    static void draw(WorldInk ink, DisplayMotion d) {
        var era=d.plate.era();
        int copper=metal(era);
        double weight=switch(era) {
            case HEARTH -> 7.2;
            case MILL -> 6.1;
            case FOUNDRY -> 8.6;
            case STAR -> 4.2;
        };
        int active=DisplayButtons.colour(d.view.link().tuned());
        boolean linked=d.view.link().reading()!=null;
        boolean compact=!d.pages.isEmpty();
        boolean bright=era==Era.STAR && linked;
        for(int sign:new int[]{1,-1}){
            boolean carried=ink.carries(sign==1?LEFT:RIGHT);
            double outer=carried?-ConsoleOutline.X:32;
            int lanes=era==Era.HEARTH || !ink.close?1:3;
            for(int k=0;k<lanes;k++){
                double offset=k*20;
                int pigment=k==1 && linked?active:copper;
                boolean live=k==1 && bright;
                double bend=(carried?2:54)+offset*.43;
                double a=PASS[k],b=PASS[5-k];
                double end=compact?48:115;
                // The staggered bends and solder pads sit directly under the rim.
                path(ink,sign,pigment,weight,live,outer,a,bend,a,bend+38,a+38,end+46,a+38);
                path(ink,sign,pigment,weight,live,outer,b,bend,b,bend+38,b-38,end+46,b-38);
                if(!carried && k==0) {
                    pad(ink,at(sign,outer),a,copper,8);
                    pad(ink,at(sign,outer),b,copper,8);
                }
            }
            if(carried&&ink.close) {
                for(int rail=0;rail<2;rail++){
                    double x=at(sign,-22),y=rail==0?111:267;
                    int gold=alloy(ink);
                    ink.mould.shoe(x-8,y-32,16,64,2,6.1,shade(gold,.46),gold);
                    ink.solid(x-5,y-27,3,54,6.3,shade(gold,1.54),ink.print);
                }
            }
            // Return along the outside of the gauge into the selector bus.
            double x=compact?23:48;
            path(ink,sign,copper,weight,false,x+39,-26,x+5,8,x+5,61,x+64,120);
            path(ink,sign,copper,weight,false,x+39,413,x+39,380,x+5,346,x+5,318,x+74,249);
            if(!compact && ink.close) {
                path(ink,sign,copper,3.5,false,x+66,-26,x+19,21,x+19,54,x+103,138);
                path(ink,sign,copper,3.5,false,x+64,414,x+64,373,x+18,327,x+18,320,x+103,235);
            }
            if(ink.close){
                pad(ink,at(sign,x+5),58,copper,7.3);
                pad(ink,at(sign,x+39),379,copper,7.3);
            }
        }
        if(ink.close) {
            if(ink.carries(TOP)) spine(ink,era,copper,active,bright,true);
            if(ink.carries(BOTTOM)) spine(ink,era,copper,active,bright,false);
        }
        if(compact && ink.close) for(var k:d.pages){
            path(ink,1,copper,4,false,k.x(),255,k.x(),290,k.x()+12,302,k.x()+12,326);
            path(ink,1,copper,4,false,k.x(),332,k.x(),374,k.x()-14,388,k.x()-14,409);
            pad(ink,k.x(),374,copper,5.2);
        }
        if(!compact && d.view.page().index()>=0 && ink.close) {
            for(int i=0;i<2;i++) {
                double x=i==0?127:401;
                path(ink,1,copper,5,false,x,239,x,389,x+(i==0?20:-20),409);
            }
        }
    }

    private static void spine(WorldInk ink,Era era,int trim,int active,boolean bright,boolean top) {
        double seam=top?-ConsoleOutline.Y:H+ConsoleOutline.Y;
        int k=top?1:-1;
        int routes=era==Era.HEARTH?1:3;
        for(int sign:new int[]{1,-1}) {
            for(int i=0;i<routes;i++) {
                double x=172-i*18,step=17+i*9;
                path(ink,sign,i==1?active:trim,5,bright && i==1,
                        x,seam,x,seam+k*step,x+46,seam+k*(step+46),236,seam+k*(step+46));
                pad(ink,at(sign,x),seam+k*step,trim,6.5);
            }
            double x=at(sign,114);
            path(ink,sign,trim,5,false,114,seam,114,seam+k*55,80,seam+k*89,48,seam+k*89);
            ink.mould.shoe(x-11,seam+k*32-16,22,32,1.4,6,shade(trim,.54),shade(trim,1.2));
            ink.solid(x-7,seam+k*32-7,14,14,6.25,0xff372116,ink.light);
            ink.solid(x-5,seam+k*32-4,10,8,6.4,shade(trim,1.33),ink.print);
        }
    }

    private static double at(int sign,double x){return sign>0?x:W-x;}

    static void path(WorldInk ink,int side,int copper,double w,boolean glow,double... v) {
        for(int i=2;i<v.length;i+=2) {
            double x=at(side,v[i-2]),y=v[i-1],dx=at(side,v[i])-x,dy=v[i+1]-y;
            double len=hypot(dx,dy);
            if(len<.05)continue;
            ink.pivot(x,y,toDegrees(atan2(dy,dx)));
            double s=min(w*.25,1.8),d=1.25;
            // Cut edge, recess, conductor, rolled highlight.
            ink.solid(x-s,y-w*.5-2,len+2*s,w+4,d,shade(copper,.42),ink.light);
            ink.solid(x-s,y-w*.5-1.5,len+2*s,w+2.5,d+.18,0xff100e0c,ink.light);
            ink.solid(x-s,y-w*.5,len+2*s,w,d+.34,shade(copper,.86),ink.light);
            ink.solid(x-s,y-w*.5+.2,len+2*s,w*.36,d+.46,shade(copper,glow?1.57:1.3),ink.print);
            if(glow)ink.solid(x-s,y-.38,len+2*s,w*.45,d+.55,shade(copper,1.29),0xf000f0);
            ink.pop();
        }
    }

    static void pad(WorldInk ink,double x,double y,int metal,double r) {
        ink.pivot(x,y,45);
        ink.slab(x-r,y-r,2*r,2*r,1.94,2.6,shade(metal,.4),metal);
        ink.solid(x-.52*r,y-.52*r,r*1.04,r*1.04,2.65,0xff251912,ink.light);
        ink.solid(x-.22*r,y-.22*r,.44*r,.44*r,2.74,shade(metal,1.45),ink.print);
        ink.pop();
    }
}
