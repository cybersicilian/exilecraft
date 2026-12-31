package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.multiblock.panel.PanelShape.*;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.ConsoleOutline.*;
import static com.cybersicilian.exile_core.ui.client.machine.DisplayCircuit.pad;
import static com.cybersicilian.exile_core.ui.client.machine.DisplayCircuit.path;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Era;

/** Recessed feed and return paths terminate under the outer edges of the
 * working dies. Only a real adjacent edge has a ferrule on the joint. */
final class EtchedBus {
    private EtchedBus() {}

    static void draw(WorldInk ink, Era era) {
        int copper=shade(alloy(ink),era==Era.HEARTH?.62:.74);
        int gold=alloy(ink);
        boolean lit=ink.energized && era==Era.STAR;
        int count=era==Era.HEARTH?1:2;
        for(int side:new int[]{1,-1}) {
            boolean join=ink.joins(side==1?LEFT:RIGHT);
            double edge=join?-X:25;
            for(int lane=0;lane<count;lane++) {
                int hue=lane==1 && lit?ink.finish.light():copper;
                double a=133+lane*14;
                double bend=join?7+lane*6:43+lane*6;
                path(ink,side,hue,5,lit && lane==1,edge,a,bend,a,bend+34,a+34,113,a+34);
                path(ink,side,copper,4.3,false,edge,239+lane*13,bend+4,239+lane*13,
                        bend+48,283+lane*13,162,283+lane*13);
                if(!join && lane==0) {
                    pad(ink,side==1?edge:W-edge,a,copper,7.6);
                    pad(ink,side==1?edge:W-edge,239,copper,7.6);
                }
            }
            if(join) {
                double x=side==1?edge+16:W-edge-16;
                for(int y:new int[]{141,246}) {
                    ink.mould.shoe(x-8,y-21,16,42,1.35,8,shade(iron(ink),.58),gold);
                    ink.solid(x-4.4,y-17,3.5,34,8.21,shade(gold,1.25),ink.print);
                }
            }
            if(ink.joins(TOP)) {
                path(ink,side,copper,5,false,69,-Y,69,-49,124,6,124,111);
                path(ink,side,copper,3,false,83,-Y,83,-53,138,2,138,102);
            }
            if(ink.joins(BOTTOM)) {
                path(ink,side,copper,5,false,69,H+Y,69,381,117,333,117,283);
                path(ink,side,copper,3,false,83,H+Y,83,387,131,339,131,296);
            }
        }
    }

    static void switchRail(WorldInk ink,boolean paired) {
        int trim=alloy(ink);
        for(int side:new int[]{1,-1}) {
            if(!paired) {
                // Independent switches keep separate feedthroughs and return traces.
                path(ink,side,trim,4.5,false,87,75,87,12,119,-20,192,-20,220,8,220,77);
                path(ink,side,shade(trim,.86),3.8,false,104,76,104,21,131,-6,185,-6,205,14,205,76);
                pad(ink,side==1?119:W-119,-20,trim,7.4);
                pad(ink,side==1?192:W-192,-20,trim,7.4);
            }
            path(ink,side,trim,5,false,50,204,50,312,86,348,153,348);
            path(ink,side,shade(trim,.77),3.8,false,64,211,64,307,90,333,158,333);
            pad(ink,side==1?86:W-86,348,trim,6);
        }
    }
}
