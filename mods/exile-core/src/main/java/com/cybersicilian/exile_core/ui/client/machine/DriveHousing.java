package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

/** Mount the authored 160 by 112 mechanism in the available opening. A static pipe
 * reaching the edge of the die seats in a ferrule. The other edges carry stays.
 * Decorations do not add interaction targets or report flow. */
final class DriveHousing {
    private DriveHousing() {}

    static void draw(WorldInk ink,Rig rig,Area box,double turn,boolean moving,boolean loaded,
                     boolean output,boolean fault,boolean heating,FaceGlass glass) {
        boolean lit=heating && !fault;
        var view=DriveView.housing(box,ink.close);
        double x=view.x(),y=view.y(),scale=view.sx();
        var old=ink.incident;
        try {
            if(ink.close) {
                ink.incident=lit?emitter(ink,rig,x,y,scale,turn,loaded,output):null;
                mount(ink,rig,box,x,y,scale);
            } else ink.slab(box.x(),box.y(),box.w(),box.h(),1,2,ink.stock.rim(),0x160f0a);
            ink.plane(3);
            if(ink.incident!=null)
                ink.shade(InstrumentSprite.HALO,x,y,160*scale,112*scale,ink.finish.light(),ink.finish.glow());
            ink.heat(lit,turn);
            ink.incident=null;
            view.push(ink);
            MachineDrive.mechanism(ink,rig,turn,moving,loaded,output,fault,lit,glass);
            ink.pop();
            if(ink.close) ink.pane(box.x()+4.8,box.y()+4.8,box.w()-9.6,box.h()-9.6,ink.depth());
        } finally {
            ink.incident=old;
            ink.heat(false,turn);
        }
    }

    private static RadiantGlass.Light emitter(WorldInk ink,Rig rig,double x,double y,double s,
                                               double turn,boolean loaded,boolean output) {
        for(var layer:rig.layers()) {
            if(layer.motion()!=Motion.HEAT || !MachineDrive.visible(layer,true,loaded,output,false))continue;
            var a=layer.area();
            var glass=ink.shell.skin().radiance();
            return glass.emit(true,turn,x+a.cx()*s,y+a.cy()*s,a.w()*.5*s,a.h()*.5*s,y+a.bottom()*s+3);
        }
        return null;
    }

    private static void mount(WorldInk ink,Rig rig,Area b,double x,double y,double scale) {
        int cast=iron(ink),trim=alloy(ink);
        CaseFittings.wellAt(ink,b.x()+1,b.y()+1,b.w()-2,b.h()-2,5.7,13,
                DriveCasting.cover(ink)+.85,shade(cast,.84),trim);
        double left=b.x()+6,right=b.end()-6,clearance=x-left;
        if(clearance>9) {
            for(int side=-1;side<=1;side+=2) {
                boolean coupled=false;
                double start=side<0?left:right-clearance;
                for(var layer:rig.layers()) {
                    if(layer.motion()!=Motion.FIXED || layer.when()!=Visible.ALWAYS ||
                            layer.sprite()!=InstrumentSprite.PIPE || layer.rotation()!=0)continue;
                    var a=layer.area();
                    if(side<0?a.x()>2:a.end()<158)continue;
                    double h=clamp(a.h()*.5*scale,4,19);
                    double axis=y+a.cy()*scale;
                    if(axis-h<b.y()+7 || axis+h>b.bottom()-7)continue;
                    double lap=scale*4;
                    pipe(ink,side<0?start:start-lap,axis,clearance+lap,h,side,trim,cast);
                    coupled=true;
                }
                if(clearance>17) {
                    double width=min(19,clearance*.51);
                    double dx=side<0?start:start+clearance-width;
                    // Two bolted shoes with a break for the pipe. A solid spine
                    // joins them when there is no flange through this wall.
                    if(!coupled)
                        ink.mould.shoe(dx+1,b.y()+12,width-2,b.h()-24,2.37,5.6,shade(cast,.65),cast);
                    for(int j=0;j<2;j++) {
                        double mid=b.cy()+(j==0?-.31:.31)*b.h();
                        double span=min(19,b.h()*.19);
                        ink.mould.shoe(dx,mid-span*.5,width,span,2.27,6.2,cast,shade(cast,1.26));
                        if(ink.shell.fasteners())stud(ink,dx+width*.5,mid,min(width,span)*.21,trim);
                    }
                }
            }
        }
        double margin=y-b.y()-6;
        if(margin>12) {
            double length=min(b.w()*.76,160*scale);
            int metal=shade(cast,.84);
            for(int sign=-1;sign<=1;sign+=2) {
                double h=min(14,margin*.76);
                double yy=sign<0?y-h:b.bottom()-6-margin;
                ink.mould.shoe(b.cx()-length*.5,yy,length,h,2.4,6.4,metal,cast);
                ink.stockFace(b.cx()-length*.4,yy+h*.32,length*.8,h*.36,6.53,trim);
            }
        }
    }

    private static void pipe(WorldInk ink,double x,double y,double w,double h,int side,int gold,int metal) {
        double shoulder=min(w*.38,max(5,h*.7));
        double at=side<0?x:x+w-shoulder;
        ink.solid(x,y-h*.4,w,h+3,2.35,0xff100b08,ink.light);
        int colour=shade(gold,.87);
        if(ink.incident!=null)colour=ink.incident.tint(colour,x+w*.5,y,9,-side,0,0);
        ConsoleFace.tube(ink,x,y-h*.5,w,h,colour);
        ink.mould.shoe(at,y-h,shoulder,h*2,2.3,10.5,shade(metal,.71),gold);
        ink.solid(at+shoulder*.21,y-h*.78,shoulder*.17,h*1.55,10.6,shade(gold,1.42),ink.print);
        if(w>27) {
            double px=side<0?x+w-7:x+3;
            ink.mould.shoe(px,y-h*.71,4,h*1.42,2.45,10.4,shade(gold,.74),gold);
        }
    }
}
