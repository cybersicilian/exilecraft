package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Plate;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import com.cybersicilian.exile_core.ui.client.machine.RackLayout.Plane;
import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;

/** A hand meets the cap, not the block behind it. The server still checks the same
 * face, paid installation, sight envelope and reach. No cursor position goes on the wire. */
final class GripPlane {
    private record Scale(Plane plane,SwitchBinding binding,double depth,int height) {
        boolean marked(Plate.Aim at) {
            return at!=null && binding.spec().rotary().marked(binding,
                    plane.x(at.u()*W),plane.y(at.v()*height))>=0;
        }
        double radius(Plate.Aim at) {
            if(at==null)return Double.POSITIVE_INFINITY;
            return binding.spec().rotary().radius(plane.x(at.u()*W),plane.y(at.v()*height));
        }
    }
    private record Contact(Area face,double depth,Scale scale) {}
    private int height=H;
    private double picked=-1;
    private final ArrayList<Contact> raised=new ArrayList<>(3);

    void clear() { raised.clear(); }

    /** Only the handle and the surrounding clearance are live. Empty metal, lamps
     * and neighbouring tabs cannot fire a setting when viewed at an angle. */
    static Area contact(ControlRack.Shape shape,Plane p) {
        return switch(shape) {
            case START -> p.box(10,0,59,60);
            case STOP -> p.box(23,0,51,54);
            // The two outside legend cuts extend beyond the knob itself.
            case SELECTOR -> p.box(0,0,100,60);
            case RUN_HOLD -> p.box(SwitchJoints.GRIP_X-SwitchJoints.GRIP_HALF-5,0,
                    2*SwitchJoints.GRIP_HALF+10,60);
            case CRANK -> p.box(SwitchJoints.RIM_X-31,0,74,60);
            default -> p.box(0,0,100,60);
        };
    }

    void track(WorldInk ink,SwitchMotion h,Plane plane) {
        height=ink.height();
        var shape=h.binding.spec().shape();
        double lift=switch(shape) {
            case START -> SwitchJoints.startHeight(h.push());
            case STOP -> SwitchJoints.stopHeight(h.push());
            case SELECTOR -> SwitchJoints.selectorHeight(h.push());
            case REVERSER -> SwitchJoints.KNOB_Z;
            case RUN_HOLD -> 14-h.push();
            case CRANK -> SwitchJoints.crankHeight(h.push());
            case SLIDE_GATE -> SwitchJoints.gateHeight(h.push());
            default -> 9;
        };
        double distance=ink.shell.offset()+HousingBook.UNIT*ink.capDepth(lift,plane.scale());
        var scale=shape==ControlRack.Shape.SELECTOR && h.binding.main().max()<=6?
                new Scale(plane,h.binding,ink.shell.offset()+HousingBook.UNIT*
                        ink.capDepth(RotaryDrive.SCALE_Z,plane.scale()),height):null;
        raised.add(new Contact(contact(shape,plane),distance,scale));
    }

    Plate.Aim through(Plate plate,Vec3 eye,Vec3 ray,Plate.Aim base) {
        return through(plate,eye,ray,base,false);
    }

    Plate.Aim through(Plate plate,Vec3 eye,Vec3 ray,Plate.Aim base,boolean gripped) {
        // Use the depth at first contact for the whole gesture. The handle
        // sinks as the spring compresses, even under a stationary hand.
        if(gripped && picked>0)return plate.aim(eye,ray,picked).orElse(null);
        picked=-1;
        if(raised.isEmpty()) return base;
        Plate.Aim result=base;
        double highest=-1;
        for(var part:raised) {
            double depth=part.depth();
            var at=plate.aim(eye,ray,depth).orElse(null);
            var scale=part.scale();
            if(scale!=null && scale.radius(at)>=RotaryDrive.RIM) {
                // An uncovered Roman numeral is on the recessed dial plate.
                // A ray intercepted by the cap cannot operate the mark behind it.
                var cut=plate.aim(eye,ray,scale.depth()).orElse(null);
                if(scale.marked(cut)) {
                    at=cut;
                    depth=scale.depth();
                } else if(scale.radius(at)>20 || scale.marked(at))at=null;
            }
            if (at!=null && part.face().has(at.u()*W,at.v()*height)) {
                if(depth>highest) { highest=depth;result=at; }
            } else if(highest<0 && base!=null && part.face().has(base.u()*W,base.v()*height)) {
                // The surface behind the grip would have been hit, but the actual
                // cap was missed. Do not redirect that hand onto an adjacent tab.
                result=new Plate.Aim(0,0);
            }
        }
        picked=highest;
        return result;
    }
}
