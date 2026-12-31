package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.ConsoleOutline.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import net.minecraft.util.FastColor;
import java.util.HashMap;
import java.util.Map;

/** One casting per connected face, divided on the block boundaries so culling never
 * loses a neighbouring panel. Only the small fasteners disappear with distance. */
final class CabinetSeam {
    private CabinetSeam() {}
    private record Key(int joins,double corner,double lip) {}
    private static final Map<Key, ConsoleOutline[]> profiles=new HashMap<>();

    private static ConsoleOutline[] profile(Key key) {
        var found=profiles.get(key);
        if(found!=null) return found;
        if(profiles.size()>=256) profiles.clear();
        double line=clamp(key.lip()*1.54,15,20.5);
        double[] at={0,4.5,8.6,19.6,23.5,THROAT-line,THROAT-4.2,THROAT};
        var contours=new ConsoleOutline[at.length];
        for(int i=0;i<at.length;i++) contours[i]=new ConsoleOutline(key.joins(),key.corner(),at[i]);
        profiles.put(key,contours);
        return contours;
    }

    static int alloy(WorldInk ink) {
        int trim=ink.shell.skin().trim();
        return ink.metal==null?trim:FastColor.ARGB32.lerp(.88f,trim,ink.metal.metal());
    }
    static int iron(WorldInk ink) {
        int casting=ink.shell.skin().casting();
        return ink.metal==null?casting:FastColor.ARGB32.lerp(.54f,casting,shade(ink.metal.metal(),.48));
    }

    static void connect(WorldInk ink,Era era) {
        var local=ink.metal;
        if (!ink.receiver) {
            ink.sharedEdges=ink.shape.joins() & (LEFT|RIGHT|TOP|BOTTOM);
            ink.metal=ink.rim;
        }
        casing(ink);
        // Both halves of a connector need the same footprint on mixed-grade walls.
        if (!ink.receiver && ink.close && ink.shape.joined()) EtchedBus.draw(ink,era);
        ink.metal=local;
    }

    private static void casing(WorldInk ink) {
        var shell=ink.shell;
        var mould=ink.mould;
        var p=profile(new Key(ink.shape.joins(),shell.corner(),shell.lip()));
        double back=-shell.drawingDepth();
        int cast=iron(ink),gold=alloy(ink),dark=shade(cast,.42);
        // From the block casing up to a cut metal ridge, then the recessed brass lip.
        double crown=CornerPlate.rim(shell);
        p[0].sweep(mould,back,p[0],2,shade(cast,.48));
        p[0].sweep(mould,2,p[1],15,shade(cast,.7));
        p[1].sweep(mould,15,p[2],18.9,shade(cast,1.27));
        p[2].sweep(mould,18.9,p[3],18.9,shade(cast,.69));
        p[3].sweep(mould,18.9,p[4],8,dark);
        p[4].sweep(mould,8,p[5],8,0x160f0d);
        p[5].sweep(mould,8,p[5],crown-6,shade(gold,.52));
        p[5].sweep(mould,crown-6,p[6],crown,shade(gold,.84));
        p[6].sweep(mould,crown,p[7],crown-1.5,shade(gold,1.24));
        p[7].sweep(mould,crown-1.5,p[7],1,shade(gold,.39));
        p[7].close(ink);
        // A receiver can still have independent, unlinked neighbours.
        boolean l=ink.joins(LEFT),r=ink.joins(RIGHT),t=ink.joins(TOP),b=ink.joins(BOTTOM);
        double half=clamp(shell.lip()*1.28,14,19);
        for(int side=0;side<2;side++) {
            if((side==0?l:r) && !ink.carries(side==0?LEFT:RIGHT)) {
                double x=side==0?-X:W+X;
                double top=-Y+(ink.joins(side==0?TOP_LEFT:TOP_RIGHT)?0:PAD_Y+THROAT);
                double end=H+Y-(ink.joins(side==0?BOTTOM_LEFT:BOTTOM_RIGHT)?0:PAD_Y+THROAT);
                brass(ink,x,top,end-top,side==0,half,gold);
            }
            if((side==0?t:b) && !ink.carries(side==0?TOP:BOTTOM)) {
                double y=side==0?-Y:H+Y;
                double left=-X+(ink.joins(side==0?TOP_LEFT:BOTTOM_LEFT)?(ink.carries(LEFT)?0:half):PAD_X+THROAT);
                double end=W+X-(ink.joins(side==0?TOP_RIGHT:BOTTOM_RIGHT)?(ink.carries(RIGHT)?0:half):PAD_X+THROAT);
                ink.pivot(left,y,-90);
                brass(ink,left,y,end-left,side==1,half,gold);
                ink.pop();
            }
        }
        if (!ink.close) return;
        if(shell.fasteners())CornerPlate.fix(ink);
        if(!t && shell.hinges() && (!l || !r)) {
            double x=W*.5;
            if(!l) x=101;
            else if(!r)x=W-101;
            strap(ink,x,-Y+PAD_Y,cast,gold);
        }
        if(!b) for(int i=0;i<2;i++) {
            if(i==0?l:r) continue;
            double x=i==0?62:W-124;
            mould.shoe(x,H+Y-PAD_Y-5,62,28,back,3.5,cast,shade(cast,1.24));
            ink.solid(x+3,H+Y-PAD_Y+14,56,5,3.72,shade(cast,.53),ink.light);
        }
        if(shell.ears()) for(int i=0;i<2;i++) {
            if(i==0?l:r)continue;
            double x=i==0?-X+18:W+X-18;
            for(double y:new double[]{40,H-82})
                CaseFittings.lug(ink,x,y,i==0?-1:1,back,cast,gold);
        }
    }

    private static void brass(WorldInk ink,double x,double y,double length,boolean right,double width,int metal) {
        // Each half stops at the physical cut. At a full cross joint the
        // continuous stiles carry the load and the rails butt up to them.
        double a=right?x:x-width;
        double z=CornerPlate.rim(ink.shell)-1.38;
        double b=a+width;
        var m=ink.mould;
        ink.slab(a,y,width,length,1.01,4.3,0x160e09,shade(metal,.32));
        m.face(a,y+length,a,y,4.3,a+2.4,y+length,a+2.4,y,z-2.42,shade(metal,.66));
        m.face(a+2.4,y+length,a+2.4,y,z-2.42,a+4.3,y+length,a+4.3,y,z,shade(metal,1.39));
        ink.stockFace(a+4.3,y,width-8.6,length,z,shade(metal,.94));
        m.face(b-2.4,y,b-2.4,y+length,z-2.42,b-4.3,y,b-4.3,y+length,z,shade(metal,.81));
        m.face(b,y,b,y+length,4.3,b-2.4,y,b-2.4,y+length,z-2.42,shade(metal,.59));
        ink.solid(right?a+4.5:b-6,y,1.5,length,z+.19,shade(metal,1.31),ink.print);
    }

    static void stud(WorldInk ink,double x,double y,double r,int metal) {
        int nut=shade(metal,.61);
        ink.mould.shoe(x-r-2,y-r+1,2*r+5,2*r+4,1.03,2.6,0x100b08,0x100907);
        ink.mould.shoe(x-r,y-r,2*r,2*r,2.61,8.2,nut,metal);
        ink.plane(8.3);
        ink.die(InstrumentSprite.SCREW,x-r+.4,y-r+.4,2*r-.8,2*r-.8);
    }

    private static void strap(WorldInk ink,double x,double y,int metal,int gold) {
        double back=-ink.shell.drawingDepth();
        ink.mould.shoe(x-22,y-13,44,32,back,15.5,shade(metal,.64),metal);
        ink.mould.shoe(x-15,y-15,30,37,back*.94,20.5,gold,shade(gold,1.27));
        ink.solid(x-9,y-11,5,29,20.7,shade(gold,1.53),ink.print);
    }
}
