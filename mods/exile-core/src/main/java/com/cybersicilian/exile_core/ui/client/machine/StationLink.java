package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.ControlRack.Shape.*;
import static com.cybersicilian.exile_core.ui.client.machine.DisplayCircuit.path;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.W;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;
import java.util.List;

/** A shared feed and moving contact belong only to opposite buttons on the
 * same command. The blade follows the confirmed catch, never finger pressure.
 * Its little inspection window has no command of its own. */
final class StationLink {
    private StationLink() {}

    static final int CENTRE=W/2+4;
    static final double PIVOT=176, LENGTH=72, SPAN=9;

    static boolean paired(List<SwitchMotion> controls) {
        if(controls.size()!=3)return false;
        var a=controls.get(0).binding;
        var b=controls.get(1).binding;
        if(a.spec().shape()!=START || b.spec().shape()!=STOP)return false;
        return a.main().key().equals(b.main().key()) && a.main().max()==1 && b.main().max()==1
                && a.spec().target()!=b.spec().target();
    }

    static double blade(SwitchMotion left) {
        double v=clamp(left.value(0),0,1);
        return (left.binding.spec().target()==0?2*v-1:1-2*v)*toDegrees(asin(SPAN/LENGTH));
    }

    /** Coordinates belong to the same logical face as the contacts. */
    static String inspect(double x,double y) {
        return abs(x-CENTRE)<16 && y>=82 && y<194?"contactor":null;
    }

    static void draw(WorldInk ink, Era era, SwitchMotion left) {
        int trim=alloy(ink),body=iron(ink);
        int line=era==Era.HEARTH?shade(trim,.68):shade(trim,.89);
        int ceramic=switch(era) {
            case HEARTH -> shade(body,.67);
            case MILL -> 0x99754d;
            case FOUNDRY -> 0x726964;
            case STAR -> 0xb6b9bb;
        };
        boolean charged=era==Era.STAR && ink.energized;
        var m=ink.mould;
        // The upper key rail starts at y=10. Feed shoes are set into the
        // casting above it, with only engraved leads beneath the keys.
        for(int side:new int[]{1,-1}) {
            path(ink,side,line,5.7,false,91,69,91,8,126,-27,171,-27);
            path(ink,side,shade(line,.72),3.8,false,110,69,110,16,137,-11,166,-11);
            path(ink,side,line,4.2,false,206,-26,206,1,235,30,235,80);
        }
        m.shoe(124,-52,W-248,46,1.3,5.4,shade(body,.47),shade(body,1.18));
        m.shoe(132,-45,W-264,31,5.32,7.7,shade(body,.21),shade(body,.69));
        m.shoe(148,-38,W-296,12,7.62,11.1,line,shade(trim,1.25));
        m.shoe(148,-23,W-296,5,7.62,9,shade(line,.67),line);
        // The thin illuminated fillet is fed from the working state of the
        // public plate. It stays dark on Hold or when starved, even with Run set.
        if(charged)ink.solid(148,-34,W-296,4,11.28,ink.finish.light()|0xff000000,0xf000f0);
        for(int side:new int[]{1,-1}) {
            double x=side>0?151:W-151;
            m.shoe(x-14,-49,28,40,5.51,12,ceramic,shade(ceramic,1.27));
            m.shoe(x-10,-43,20,28,11.9,13.5,shade(trim,.55),line);
            CornerPlate.bolt(ink,x,-29,8.9,13.5,4.6,trim);
            double bracket=W*.5-47*side;
            m.shoe(bracket-6,-46,12,33,7.75,13,body,shade(trim,.9));
            ink.solid(bracket-3,-43,2.1,27,13.12,shade(trim,1.35),ink.print);
        }
        // A single pivoting tongue joins the two button shoulders. It is
        // safely inside the 38-unit gap even at the widest allowed setting.
        double cx=CENTRE;
        m.shoe(cx-17.5,78,35,122,2.38,7.6,shade(body,.59),shade(body,1.33));
        m.shoe(cx-14.5,86,29,108,7.5,8.3,0x170e0b,shade(trim,.54));
        double tip=PIVOT-sqrt(LENGTH*LENGTH-SPAN*SPAN);
        for(int side:new int[]{1,-1}) {
            double x=cx+SPAN*side;
            m.shoe(x-4.8,89,9.6,23,8.26,11.4,ceramic,shade(ceramic,1.2));
            m.hex(x,tip,5.6,11.37,0,11.46,trim);
        }
        ink.pivot(cx,PIVOT,blade(left));
        m.shoe(cx-4.65,PIVOT-LENGTH-3,9.3,LENGTH+7,11.6,14,shade(line,.81),trim);
        ink.solid(cx-2.2,PIVOT-LENGTH+2,2,LENGTH-7,14.2,shade(trim,1.36),ink.print);
        ink.pop();
        CornerPlate.bolt(ink,cx,PIVOT,10,14.27,3.2,trim);
    }
}
