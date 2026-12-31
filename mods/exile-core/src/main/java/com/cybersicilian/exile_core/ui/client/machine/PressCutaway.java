package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.BenchMetal.*;
import static com.cybersicilian.exile_core.ui.client.machine.InstrumentSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Layer;
import com.cybersicilian.exile_core.ui.client.machine.PressWindow.Stroke;

/** Orthographic rendering of the same hot press as the fitted front.
 * The pipe is sized to the actual task window, including its optional scale. */
final class PressCutaway {
    private PressCutaway() {}

    static boolean draw(CabinetInk ink,InstrumentMotion motion,MachinePanel data,Area box,double feeds) {
        var skin=motion.skin;
        var drive=PressWindow.stroke(motion.rig,skin.radiance(),motion.phase(),
                motion.heating() && !InstrumentMotion.fault(data));
        if(drive==null)return false;
        var fit=DriveView.section(box);
        double sx=fit.sx(),sy=fit.sy();
        if(min(sx,sy)<.05)return false;
        double overflow=(box.w()/sx-160)*.5;
        double tube=Double.isFinite(feeds)?(feeds-fit.y())/sy:37;
        fit.push(ink);
        try {
            int stock=skin.casting(),gold=skin.trim();
            PressGuide.draw(ink,skin,drive,13);
            for(int side=0;side<2;side++)joint(ink,drive,overflow,tube,gold,side==1);
            pad(ink,skin,10,2,140,71,10,shade(stock,.39));
            pad(ink,skin,12,3,136,68,9,drive.tint(shade(stock,1.2),80,6,11,0,1,.2));
            pad(ink,skin,16,7,128,60,7,shade(stock,.53));
            pane(ink,skin,drive);
            for(int k=0;k<2;k++) {
                double x=k==0?38:108;
                pad(ink,skin,x,1,14,10,2,drive.tint(shade(stock,1.48),x+7,5,15,0,.82,.28));
                ink.tile(x+2,2,10,1.4,shade(gold,1.32));
            }
            die(ink,drive,drive.ram(),PressGuide.RAM_LEFT,drive.jaw(),PressGuide.RAM_RIGHT-PressGuide.RAM_LEFT,
                    PressGuide.SHOE);
            die(ink,drive,drive.shoe(),14,PressGuide.BASE,132,15);
        } finally {
            ink.pop();
        }
        return true;
    }

    /** The task's lead can be below the centre of the firebox, especially with a
     * progress scale below the press. A vertical elbow joins the two actual axes. */
    private static void joint(CabinetInk ink,Stroke drive,double gutter,double pipe,int brass,boolean right) {
        double entry=right?160+gutter+.45:-gutter-.45;
        double bend=right?154:6,seam=clamp(pipe,32,53);
        int metal=drive.tint(shade(brass,.94),right?146:14,37,11,right?-1:1,0,.2);
        double depth=abs(pipe-seam);
        if(depth>1.5) {
            double from=min(seam,pipe)-5;
            ink.tile(bend-5.5,from,11,depth+10,0xff211008);
            ink.tile(bend-4.7,from+.6,9.4,depth+8.8,shade(metal,.56));
            ink.tile(bend-3.8,from+1.2,6.9,depth+7.6,metal);
            ink.tile(bend-2.2,from+1.5,2.4,depth+7,shade(metal,1.51));
            ink.die(PIPE,min(entry,bend)-.4,pipe-6.4,abs(entry-bend)+.8,12.8);
            ink.die(BOLT,bend-5.45,pipe-5.45,10.9,10.9);
        } else bend=entry;
        double inner=right?136:24;
        ink.die(PIPE,min(inner,bend),seam-8,abs(inner-bend),16);
        double ferrule=right?149.3:6;
        ink.tile(ferrule,seam-9,4.7,18,shade(metal,.52));
        ink.tile(ferrule+.5,seam-8.6,2.5,17.2,metal);
        ink.tile(ferrule+.5,seam-6,3.5,3,shade(metal,1.59));
    }

    private static void pane(CabinetInk ink,ConsoleSkin skin,Stroke d) {
        double x=80-d.rx(),y=37-d.ry(),w=2*d.rx(),h=2*d.ry();
        int bronze=skin.trim();
        int lit=d.tint(shade(bronze,1.28),80,y-2,9,0,1,.18);
        int rim=d.tint(shade(bronze,.74),x-2,37,11,1,0,.25);
        pad(ink,skin,x-8,y-8,w+16,h+16,5.8,shade(bronze,.46));
        pad(ink,skin,x-5.8,y-5.8,w+11.6,h+11.6,4.7,rim);
        ink.tile(x-3.5,y-3.5,w+7,h+7,0xff100907);
        ink.tile(x-2,y-3,w+4,1.7,shade(rim,.7));
        ink.tile(x-1,y+h+1,w+2,1.6,lit);
        if(d.hot()) {
            ink.layer(d.fire(),x,y,w,h);
            if(d.light()!=null) {
                var light=d.light();
                for(int k=0;k<3;k++) {
                    int wash=alpha(light.intensity()*(.25-k*.075),light.glass().colour());
                    ink.box(x-1.45*k,y-1.45*k,w+2.9*k,h+2.9*k,1.6,wash);
                }
            }
        } else {
            for(int row=0;row<4;row++)for(int col=0;col<6;col++)
                ink.tile(x+col*w/6+.3,y+row*h/4+.3,w/6-.65,h/4-.65,shade(skin.casting(),.21+.035*((col+2*row)%4)));
        }
        ink.tile(x,y,w,3,0x550a0806);
        ink.tile(x+1,y+1,w-2,.86,0x55fff6e0);
        ink.rule(x+4,y+h*.64,x+4+h*.26,y+1,1.8,0x29fff3e6);
        ink.rule(x+7,y+h*.64,x+7+h*.26,y+1,.6,0x36fff3e6);
        for(int i=0;i<2;i++)for(int j=0;j<2;j++) {
            double u=i==0?23.6:136.4,v=j==0?15:59;
            int edge=d.tint(shade(bronze,.82),u,v,13,i==0?.8:-.8,j==0?.43:-.43,.19);
            ink.tile(u-3.64,v-3.4,7.28,7.3,0xff160d06);
            ink.tile(u-3.1,v-3.17,6.2,6.34,edge);
            ink.die(SCREW,u-2.9,v-2.9,5.8,5.8);
        }
    }

    private static void die(CabinetInk ink,Stroke drive,Layer layer,double x,double y,double w,double h) {
        ink.tile(x+1,y+1,w,h,0xce100805);
        ink.layer(layer,x,y,w,h);
        var light=drive.light();
        if(light!=null) {
            double strength=light.strength(80,y,13,0,-1,0);
            for(int i=0;i<3;i++)ink.tile(x+5,y+i*1.35,w-10,1.36,
                    alpha(strength*(.79-i*.25),light.glass().colour()));
        }
    }
}
