package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.ConsoleOutline.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;

/** The end of each brass stile bears on its own casting. At a T, two
 * fasteners straddle the seam. Neither a through joint nor an inside return
 * has an exposed end. A receiver spanning two modules has no stile there. */
final class CornerPlate {
    private CornerPlate() {}

    record Seat(double x,double y,double radius) {}

    static Seat seat(int mask,int bridge,double lip,boolean west,boolean up) {
        int a=west?LEFT:RIGHT,b=up?TOP:BOTTOM;
        if((bridge&(a|b))!=0 || (mask&(a|b))==(a|b))return null;
        double r=clamp(15+lip*.32,17.5,20.5);
        double dx=(mask&a)!=0?r+2:PAD_X+THROAT+6;
        double dy=(mask&b)!=0?r+2:PAD_Y+THROAT+6;
        return new Seat(west?-X+dx:W+X-dx,up?-Y+dy:H+Y-dy,r);
    }

    static double limit(HousingBook.Shell shell) {
        return (MachinePlates.MAX_REACH-shell.offset())/HousingBook.UNIT-.5;
    }

    static double rim(HousingBook.Shell shell) {
        return min(limit(shell)-5.6,18.5+4.35*shell.skin().recess());
    }

    static void fix(WorldInk ink) {
        int metal=alloy(ink),iron=iron(ink);
        double top=rim(ink.shell);
        for(int i=0;i<4;i++) {
            var s=seat(ink.shape.joins(),ink.sharedEdges,ink.shell.lip(),(i&1)==0,i<2);
            if(s==null)continue;
            double x=s.x,y=s.y,r=s.radius;
            // A contact shadow below the clamp, a wide splayed shoulder,
            // then a bright cut and a compression washer set into the face.
            var m=ink.mould;
            m.band(x-r+.6,y-r+1.1,2*r+.7,2*r+.6,r*.54,1.14,4,1.19,shade(iron,.19));
            m.band(x-r,y-r,2*r,2*r,r*.54,1.28,1.45,top-2.4,shade(iron,.5));
            m.band(x-r+1.45,y-r+1.45,2*r-2.9,2*r-2.9,r*.49,top-2.4,2.5,top+.22,shade(metal,1.17));
            m.band(x-r+3.95,y-r+3.95,2*r-7.9,2*r-7.9,r*.41,top+.22,4,top+.25,shade(metal,.89));
            m.hex(x,y,r*.77,top+.44,0,top+.44,shade(metal,.86));
            bolt(ink,x,y,r*.66,top+.62,4.54,metal);
        }
    }

    /** Washer, bright bevel and recessed slot. Affixed directly to the cap,
     * without the square shadow baked into the low-resolution screw sprite. */
    static void bolt(WorldInk ink,double x,double y,double r,double z,double lift,int metal) {
        var m=ink.mould;
        lift=min(lift,limit(ink.shell)-z-.3);
        if(lift<=.1)return;
        m.hex(x,y,r,z,r*.93,z+.18,0x1b100c);
        m.hex(x,y,r*.93,z+.18,0,z+.18,0x24140a);
        m.hex(x,y,r*.8,z+.2,r*.8,z+lift*.63,shade(metal,.52));
        m.hex(x,y,r*.8,z+lift*.63,r*.64,z+lift,shade(metal,1.29));
        m.hex(x,y,r*.64,z+lift,0,z+lift,shade(metal,.88));
        double l=r*1.02;
        ink.solid(x-l*.5,y-r*.12,l,r*.23,z+lift+.09,shade(metal,.21),ink.light);
        ink.solid(x-l*.5,y+r*.11,l,r*.11,z+lift+.14,shade(metal,1.39),ink.print);
    }
}
