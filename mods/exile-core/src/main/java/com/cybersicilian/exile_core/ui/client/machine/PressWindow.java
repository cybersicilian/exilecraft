package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import net.minecraft.client.renderer.LightTexture;

/** A close section through the press, its guides and sight glass. The existing
 * drive layers supply the cam, movable die, anvil and actual heat source. */
final class PressWindow {
    private PressWindow() {}

    record Fit(Area box,double across,double scale) {
        DriveView view() { return DriveView.centred(box,across,scale); }
        double outlet(int sign) { return box.cx()+80*across*sign; }
        double axis() { return box.cy()-19.5*scale; }
    }
    static Fit fit(Area box) {
        double scale=min((box.w()-1.)/160,(box.h()-1.)/112);
        return new Fit(box,min((box.w()-1.)/160,scale*1.26),scale);
    }

    record Stroke(Layer ram,Layer shoe,Layer fire,double jaw,double rx,double ry,
                  RadiantGlass.Light light,boolean hot) {
        double clearance() { return PressGuide.BASE-jaw-PressGuide.SHOE; }
        double collarClearance() { return PressGuide.FOOT-jaw-PressGuide.COLLAR_INSET-PressGuide.COLLAR; }
        int tint(int colour,double x,double y,double z,double nx,double ny,double nz) {
            return light==null?colour:light.tint(colour,x,y,z,nx,ny,nz);
        }
    }

    /** Both views derive the stroke from the configured cam, with the same
     * bounded travel and light source. Old definition sets retain the stock drive. */
    record Parts(Layer ram,Layer shoe,Layer fire) {}
    static Parts parts(Rig rig,RadiantGlass glass) {
        if(!glass.press() || !rig.firebox()) return null;
        Layer ram=null,shoe=null,source=null;
        for(var part:rig.layers()) {
            if(part.motion()==Motion.HEAT) source=part;
            if(part.sprite()!=InstrumentSprite.PLATEN)continue;
            if(part.motion()==Motion.LIFT)ram=part;
            if(part.motion()==Motion.FIXED)shoe=part;
        }
        return ram==null || shoe==null || source==null?null:new Parts(ram,shoe,source);
    }

    static Stroke stroke(Rig rig,RadiantGlass glass,double phase,boolean heating) {
        var parts=parts(rig,glass);
        if(parts==null) return null;
        var ram=parts.ram();
        var cam=InstrumentPose.of(ram,phase*ram.speed()+ram.offset());
        double jaw=PressGuide.head(cam.y()-ram.area().y());
        double rx=47*glass.aperture(),ry=20.5*glass.aperture();
        return new Stroke(ram,parts.shoe(),parts.fire(),jaw,rx,ry,glass.emit(heating,phase,80,37,rx,ry,jaw),heating);
    }

    static boolean draw(WorldInk ink,Rig rig,Area box,double phase,boolean heating) {
        var glass=ink.shell.skin().radiance();
        Stroke drive=stroke(rig,glass,phase,heating);
        if(drive==null) return false;
        double rx=drive.rx(),ry=drive.ry(),jaw=drive.jaw();
        var light=drive.light();
        var fit=fit(box);
        fit.view().push(ink);
        var saved=ink.incident;
        ink.incident=light;
        ink.heat(heating,phase);
        try {
            int iron=iron(ink),brass=alloy(ink);
            double lip=clamp(8+ink.shell.skin().recess()*6,10,17);
            ink.solid(18,8,126,64,2.08,0xff120c0a,ink.light);
            PressGuide.draw(ink,ink.shell.skin(),drive,lip);
            for(int i=0;i<2;i++)feed(ink,i==0?0:135,iron,brass);
            // The shoulder fills the width left by a custom sight aperture.
            // Its high spot is below the lip; none of it reaches into the glass.
            for(int i=0;i<2;i++) {
                double width=58-rx-4.8;
                double start=i==0?22:80+rx+4.8;
                ink.stockFace(start,12,width,50,lip-.8,shade(iron,.88));
                ink.stockFace(start+.5,13,width-1,1.4,lip-.71,shade(iron,1.47));
            }
            casing(ink,iron,brass,lip);
            // The opening stays dark at rest. The rim and studs receive only
            // the light emitted from the current, server-confirmed working view.
            double x=80-rx,y=37-ry,w=rx*2,h=ry*2;
            ink.solid(x-.3,y-.4,w+.6,h+.8,4.3,0xff140e0b,ink.light);
            if(heating) {
                ink.plane(4.6);
                ink.layer(drive.fire(),x-.35,y-.2,w+.7,h+.4);
            } else {
                for(int row=0;row<4;row++) for(int col=0;col<6;col++) {
                    double dx=x+col*w/6,dy=y+row*h/4;
                    ink.stockFace(dx+.32,dy+.3,w/6-.65,h/4-.65,5,shade(iron,.23+.035*((col+2*row)%4)));
                }
            }
            if(ink.close) {
                double cover=lip-.48;
                elements(ink,drive,x,y,w,h,cover,iron);
                ink.pane(x,y,w,h,cover);
                if(light!=null) {
                    // Edge reflection fades into the cooler outer wall.
                    for(int j=0;j<3;j++) {
                        int colour=WorldInk.alpha((.32-.095*j)*light.intensity(),glass.colour());
                        ink.solid(x+j*.8,y+j*.74,w-j*1.6,.8,cover+.12+j*.05,colour,LightTexture.FULL_BRIGHT);
                        ink.solid(x+j*.8,y+h-(j+1)*.76,w-j*1.6,.8,cover+.12+j*.05,colour,LightTexture.FULL_BRIGHT);
                    }
                }
            }
            ink.mould.band(x-3.8,y-3.8,w+7.6,h+7.6,5.4,lip-.1,3.8,5.9,shade(brass,.52));
            ink.mould.band(x-4.8,y-4.8,w+9.6,h+9.6,6,lip-.23,1,lip,shade(brass,1.21));
            if(ink.close) {
                for(int side=0;side<2;side++) {
                    for(int top=0;top<2;top++) {
                        double px=side==0?24.1:135.9,py=top==0?15.7:58.3;
                        bolt(ink,px,py,lip,brass);
                    }
                    double a=side==0?38:108;
                    ink.mould.shoe(a,1,14,10.4,4,lip+2,shade(iron,.94),shade(iron,1.61));
                    ink.stockFace(a+3,2.2,8,2.2,lip+2.12,brass);
                }
            }
            // Both foul lines are outside the stroke envelope. A full lift
            // still leaves a strip of daylight between the moving and fixed dies.
            platen(ink,drive.ram(),PressGuide.RAM_LEFT,jaw,PressGuide.RAM_RIGHT-PressGuide.RAM_LEFT,
                    PressGuide.SHOE,lip,iron,light);
            platen(ink,drive.shoe(),14,PressGuide.BASE,132,15,lip,iron,light);
            ink.plane(lip+3);
        } finally {
            ink.incident=saved;
            ink.heat(false,phase);
            ink.pop();
        }
        return true;
    }

    /** Three permanent refractory ribs, not a depiction of inventory.
     * Only an energised firebox lights the cores. Leave the upper chamber
     * open to see the moving flame and the brick lining on a cold start. */
    static void elements(WorldInk ink,Stroke drive,double x,double y,double w,double h,double cover,int iron) {
        var source=drive.light();
        double front=cover-1.1;
        double foot=y+h*.88;
        int lining=shade(iron,.49);
        ink.mould.shoe(x+w*.066,foot,w*.868,h*.105,5.42,front,lining,iron);
        for (int i=-1;i<=1;i++) {
            double mid=x+w*(.5+i*.25),width=w*.173;
            double top=y+h*.54,height=foot-top;
            ink.mould.shoe(mid-width*.5,top,width,height,5.49,front-.21,lining,iron);
            double a=mid-width*.37,b=top+height*.17;
            ink.stockFace(a,b,width*.74,height*.72,front-.14,shade(iron,.72));
            if (source==null || !drive.hot()) continue;
            double heat=clamp(source.intensity(),0,1);
            ink.solid(a,b,width*.74,height*.72,front-.07,
                    WorldInk.alpha(heat,source.glass().colour()),LightTexture.FULL_BRIGHT);
            ink.solid(a+width*.08,b+height*.12,width*.58,height*.16,front,
                    WorldInk.alpha(heat*.95,0xffef94),LightTexture.FULL_BRIGHT);
        }
    }

    private static void casing(WorldInk ink,int iron,int brass,double lip) {
        var m=ink.mould;
        m.band(10,1,140,72,11,2.12,2.4,7.4,shade(iron,.38));
        m.band(12.4,3.4,135.2,67.2,9.6,7.4,1.5,9.2,shade(iron,.73));
        m.band(13,4,134,66,9,2.13,3.8,9,shade(iron,.37));
        m.band(16.8,7.8,126.4,58.4,6.8,9,3.2,lip,shade(iron,1.14));
        m.band(20,11,120,52,5,lip,1,lip+.32,shade(iron,1.48));
        m.band(21,12,118,50,4.4,lip+.32,4.5,lip-.6,shade(iron,.61));
        // Four shoulders bridge between the aperture and the dark outer return.
        double dx=47*ink.shell.skin().radiance().aperture(),dy=20.5*ink.shell.skin().radiance().aperture();
        m.band(80-dx-8,37-dy-8,dx*2+16,dy*2+16,8,lip+.46,3.24,lip+.02,shade(brass,.71));
    }

    private static void bolt(WorldInk ink,double x,double y,double z,int brass) {
        ink.mould.shoe(x-3.2,y-3,6.4,6.8,z-.54,z+.47,0x261810,0x2a211c);
        ink.mould.shoe(x-2.5,y-2.5,5,5,z+.48,z+2.5,shade(brass,.73),brass);
        ink.plane(z+2.62);
        ink.die(InstrumentSprite.SCREW,x-2.4,y-2.4,4.8,4.8);
        if(ink.incident!=null) {
            int nx=x<80?1:-1,ny=y<37?1:-1;
            var source=ink.incident;
            double gleam=source.strength(x,y,z+2,nx*.78,ny*.46,.41);
            int edge=WorldInk.alpha(.76*gleam,source.glass().colour());
            double front=ink.depth()+.15;
            ink.solid(x+nx*1.8-.33,y-1.45,.66,2.9,front,edge,LightTexture.FULL_BRIGHT);
            ink.solid(x-1.43,y+ny*1.8-.32,2.86,.64,front,edge,LightTexture.FULL_BRIGHT);
        }
    }
    private static void feed(WorldInk ink,double x,int metal,int brass) {
        ConsoleFace.tube(ink,x,30,25,13,brass);
        for(int i=0;i<2;i++) {
            double px=x+(i==0?4:14);
            ink.mould.shoe(px,26,6.4,21,4,12,brass,shade(brass,1.4));
            ink.solid(px+1,27,3.2,2,12.22,shade(brass,1.75),ink.print);
            ink.solid(px+1,43,3.2,3,12.24,shade(metal,.75),ink.light);
        }
    }
    private static void platen(WorldInk ink,Layer layer,double x,double y,double w,double h,
                               double lip,int metal,RadiantGlass.Light light) {
        ink.solid(x+.76,y+1.22,w,h,4,0xff0d0907,ink.light);
        ink.mould.shoe(x,y,w,h,4.2,lip-2.3,shade(metal,.59),shade(metal,1.14));
        ink.plane(lip-2);
        ink.layer(layer,x+.33,y+.12,w-.66,h-.24);
        if(light!=null) {
            double strength=light.strength(80,y,lip,0,-1,0);
            for(int i=0;i<3;i++) {
                double fade=strength*(.76-.25*i);
                ink.solid(x+4,y+.52+i*1.22,w-8,1.32,ink.depth()+.2+i*.05,
                        WorldInk.alpha(fade,light.glass().colour()),LightTexture.FULL_BRIGHT);
            }
        }
    }
}
