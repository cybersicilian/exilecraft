package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import net.minecraft.client.renderer.LightTexture;

/** Flanged mounting box. The front of the existing work surface stays at zero, the back
 * bears against the controller block. Ears and hinges are outside the operated rectangle. */
final class CabinetCase {
    private CabinetCase() {}

    static void mount(WorldInk ink,Era era) {
        var shape=ink.shell;
        var metal=ink.stock;
        var mould=ink.mould;
        double back=-shape.drawingDepth(),c=shape.corner(),lip=shape.lip(),e=lip+5;
        double w=W+2*e,h=H+2*e;
        int frame=metal.face(),edge=metal.accent(),joint=metal.rim();
        int dark=shade(joint,.48);
        // Soft contact at the block. No projected stroke obscures the writing surface.
        ink.solid(-e-3,-e+1,w+13,h+11,back,alpha(.25,0x100e0b),ink.light);
        ink.solid(-e-2,-e,w+8,h+7,back+.21,alpha(.47,0x100c07),ink.light);
        mould.band(-e,-e,w,h,c,back,0,back*.78,joint);
        mould.band(-e,-e,w,h,c,back*.78,4,back*.67,frame);
        mould.band(-e+4,-e+4,w-8,h-8,c-2,back*.67,0,back*.16,frame);
        mould.band(-e+4,-e+4,w-8,h-8,c-2,back*.16,0,0,dark);
        // The door overlaps the wall. Outside roll, cut face, inner step, recessed base.
        double face=6+lip*.39;
        mould.band(-e,-e,w,h,c,back*.16,0,face*.54,joint);
        mould.band(-e,-e,w,h,c,face*.54,lip*.31,face,edge);
        double x=e-lip*.31;
        mould.band(-x,-x,W+2*x,H+2*x,c-lip*.17,face,x-7,face,frame);
        mould.band(-7,-7,W+14,H+14,max(3,c-lip*.58),face,4.5,face*.38,joint);
        mould.band(-2.5,-2.5,W+5,H+5,4,face*.38,1,0,dark);
        if (!ink.close) return;
        if (shape.ears()) for(int side=0;side<2;side++) for(int row=0;row<2;row++) {
            double center=side==0?-e-10:W+e+10,y=row==0?44:H-44;
            // Centre a socket through a foot let into the backplate. The flange hides the seam.
            mould.shoe(center-13,y-23,26,46,back,back*.70,joint,frame);
            if (shape.fasteners()) bolt(ink,center,y,back*.70,8.2);
        }
        if (shape.hinges()) for(int i=0;i<2;i++) {
            double y=i==0?76:H-137;
            int pin=era==Era.HEARTH?0x4a413a:joint;
            mould.shoe(-e-7,y-4,13,69,back*.47,4,pin,edge);
            for(int k=0;k<3;k++) {
                double a=y+21*k;
                int colour=k==1?frame:pin;
                mould.shoe(-e-10,a,19,19,back*.54,10,colour,frame);
                ink.solid(-e-5,a+3,3,13,10.3,shade(edge,k==1?.99:.72),ink.print);
            }
        }
        // The access seam, in serviceable sections. Diode inlay on the ceramic door.
        for(int i=0;i<2;i++) {
            double y=i==0?-e+lip*.56:H+e-lip*.56;
            ink.solid(9,y,W-18,1.55,face+.15,shade(joint,.8),ink.light);
            if (era==Era.STAR) for(int j=0;j<8;j++) {
                ink.solid(26+j*61,y,47,1.6,face+.43,shade(ink.finish.light(),.77),LightTexture.FULL_BRIGHT);
                ink.solid(74+j*61,y-1,3.75,3.65,face+.47,shade(edge,.93),ink.print);
            }
        }
        if (shape.fasteners()) for(int i=0;i<4;i++) {
            double y=53+i*(H-106)/3.;
            bolt(ink,W+e-lip*.51-1,y,face,lip*.34);
        }
    }

    private static void bolt(WorldInk ink,double x,double y,double z,double r) {
        // Square flanged nut with clipped corners, a recessed drive and a lit cutting edge.
        var rim=ink.stock.rim();
        ink.mould.shoe(x-r,y-r,2*r,2*r,z,z+r*.6,rim,ink.stock.accent());
        double depth=z+r*.64;
        ink.solid(x-.6*r,y-.21*r,1.2*r,.4*r,depth,shade(rim,.33),ink.light);
        ink.solid(x-.6*r,y+.19*r,1.2*r,.17*r,depth,shade(ink.stock.accent(),.81),ink.print);
    }
}
