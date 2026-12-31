package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import static java.lang.Math.*;

/** Section through the machinery behind a placed sight glass. All dimensions
 * along the shaft are in cabinet units, independent of the bay's aspect ratio. */
final class DriveCasting {
    private DriveCasting() {}

    // Missing from the ordinary instrument dies. Leave fluids, fire, particles,
    // highlights and the transparent covers on their original optical passes.
    static double stock(InstrumentSprite part) {
        return switch (part) {
            case AXLE, RUNNER, PIPE, BOILER, STONE, CHAMBER, AUGER -> 5;
            case COIL, WINDING, FRAME, SHUTTLE, EYELET, TOOTH, CANOPY, REFLECTOR, GEM -> 3;
            case WIRE, SAIL, NET, REED, WICK, CUT -> 1.5;
            default -> ReliefProfile.height(part);
        };
    }

    // Use the authored index even when an earlier part is hidden by a stop,
    // empty feed or fault. Otherwise a whole train jumps along its shafts.
    private static double span(double relief) { return clamp(10*relief,5,12); }

    static double pitch(int count,double relief) { return span(relief)/count; }

    static double front(int index,double pitch) { return 6+pitch*(index+1); }

    static double cover(WorldInk ink) {
        // Glass clears the longest spindle, with the gasket just proud of it.
        return 6+span(ink.finish.relief()*ink.shell.projection())+3.3;
    }

    static boolean spindle(InstrumentSprite s) {
        return switch (s) {
            case WHEEL, ROLLER, FLYWHEEL, SPROCKET, FAN, SAW, VALVE -> true;
            default -> false;
        };
    }

    /** Draw inside the part's pivot transform. The keyed nut rotates with
     * the wheel and the axle extends through the gap to the back casting. */
    static void bearing(WorldInk ink,double x,double y,double w,double h,double face,double pitch) {
        double r=min(w,h)*.108;
        if (r<1) return;
        double cx=x+w*.5,cy=y+h*.5;
        double lift=min(2.35,pitch*.78);
        int steel=iron(ink),brass=alloy(ink);
        var m=ink.mould;
        m.hex(cx,cy,r*.68,2.32,r*.68,face,shade(steel,.82));
        m.hex(cx,cy,r*1.24,face,r*1.24,face+lift*.32,steel);
        m.hex(cx,cy,r*1.24,face+lift*.32,r,face+lift*.75,brass);
        m.hex(cx,cy,r,face+lift*.75,0,face+lift*.9,shade(brass,1.13));
        ink.solid(cx-.76*r,cy-.16*r,1.52*r,.32*r,face+lift,shade(steel,.38),ink.light);
        ink.plane(face+lift);
    }
}
