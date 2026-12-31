package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackPlate.*;
import static com.cybersicilian.exile_core.ui.client.machine.RackSprite.*;
import static com.cybersicilian.exile_core.ui.client.machine.SwitchJoints.*;
import static java.lang.Math.*;

/** Physical mountings shared by the work surface, switch drawer and the machine itself. */
final class MountedSwitches {
    private MountedSwitches() {}

    static void disconnect(InstrumentCanvas ink,double tilt,boolean running) {
        var tip=knife(tilt);
        ink.mounted(WHITE_BASE,7,3.6,86,55,3);
        ink.mounted(CONTACT,26.5,10.4,47,28,6.1);
        // Both blades share the lower bearing axis. The insulated bar rides at their free ends.
        ink.mounted(BUS,25.5,tip.y(),49,AXLE-tip.y(),8.5+tip.z(),8.5);
        for(int i=-1;i<=1;i+=2) {
            double x=50+i*PITCH/2;
            ink.mounted(CROWN,x-5.2,AXLE-5.2,10.4,10.4,10.3);
            ink.elevation(10.5);
            ink.die(InstrumentSprite.BOLT,x-3.9,AXLE-3.9,7.8,7.8);
        }
        ink.mounted(EBONY,24,tip.y()-6.5,52,13,14+tip.z());
        ink.elevation(4.2);
        lamp(ink,50,47.4,4.6,running);
    }

    static void direction(InstrumentCanvas ink,double tilt,double q,boolean left) {
        var lever=reverser(tilt,q);
        ink.mounted(MICA,1,5,98,50,2.5);
        ink.elevation(3);
        arrow(ink,ARROW_X,ARROW_Y,ARROW_W,180,left?LIT:LETTER);
        arrow(ink,100-ARROW_X,ARROW_Y,ARROW_W,0,left?LETTER:LIT);
        ink.mounted(TRACK,8.5,35,83,24,5.5);
        double rise=lever.y()-lever.knobY();
        ink.pivot(lever.x(),lever.y(),toDegrees(atan2(lever.knobX()-lever.x(),rise)));
        ink.mounted(ARM,lever.x()-3.68,lever.y()-35.8,7.36,37.7,11.6,7.8);
        ink.pop();
        ink.mounted(BALL,lever.knobX()-KNOB_R,lever.knobY()-KNOB_R,2*KNOB_R,2*KNOB_R,KNOB_Z);
        ink.mounted(CROWN,lever.x()-4.65,lever.y()-4.65,9.3,9.3,10.25);
    }

    static void startButton(InstrumentCanvas ink,double push,boolean running) {
        ink.mounted(MICA,9,4,82,52,3);
        ink.mounted(ENAMEL,8,0,63,60,6);
        double r=24.8-1.1*push;
        ink.mounted(START,39.5-r,29.4-r+1.4*push,2*r,2*r,SwitchJoints.startHeight(push));
        pilot(ink,START_LENS,running);
    }

    static void stopButton(InstrumentCanvas ink,double push,boolean held) {
        ink.mounted(DANGER,13.5,8.4,73,50,5);
        ink.mounted(COLLAR,27,24,46,28,10);
        ink.mounted(STOP,26,1.3+7.9*push,48,42-1.1*push,SwitchJoints.stopHeight(push));
        pilot(ink,STOP_LENS,held);
    }

    static void reset(InstrumentCanvas ink,double push,double open,boolean changed) {
        var end=guard(open);
        ink.mounted(KEYBED,5,10,90,48,4.3);
        ink.mounted(RESET,33.5,19+2.5*push,33,31-2*push,9.8-3.7*push);
        ink.elevation(4.6);
        lamp(ink,84,35.5,4.1,changed);
        // Past vertical the reverse of the guard faces us. Its outer lip and hinge remain full thickness.
        double up=12.8+end.z();
        double span=end.y()-HINGE;
        if (span>.04) ink.mounted(GUARD,21.5,HINGE,57,span,12.8,up);
        if (span<-.04) ink.mounted(MICA,21.5,end.y(),57,-span,up,12.8);
        ink.mounted(EBONY,37.5,end.y()-1.5,25,3,up+1.9);
        ink.mounted(EBONY,22,HINGE-3.5,56,7,16.2);
        for (int i=-1;i<=1;i+=2) {
            double x=50+i*PITCH/2;
            ink.mounted(CROWN,x-3.5,HINGE-3.5,7,7,17.4);
        }
    }

    static void keyed(InstrumentCanvas ink,double tilt,double sway) {
        ink.mounted(KEYWAY,10,.2,50,49.6,4.5);
        var k=key(tilt);
        ink.pivot(BARREL_X,BARREL_Y,toDegrees(k.angle()));
        // The eye is cut at 23,12. Its centre and the free link share one attachment point.
        ink.mounted(KEY_BIT,BARREL_X-2,BARREL_Y-12,33,24,12.7);
        ink.pop();
        ink.pivot(k.eyeX(),k.eyeY(),sway);
        ink.mounted(LINK,k.eyeX()-3.8,k.eyeY()+.9,7.6,13.1,14.6);
        ink.mounted(FOB,k.eyeX()-6.2,k.eyeY()+9.7,12.4,14.6,15.4);
        ink.pop();
    }

    static void cord(InstrumentCanvas ink,double q,boolean held) {
        ink.mounted(MICA,10,.2,80,16,3.5);
        ink.elevation(4.1);
        lamp(ink,26.5,8.2,5.35,held);
        arrow(ink,78,27,12,90,CREAM);
        double bottom=pull(q);
        for(int i=0;i<9;i++) {
            double y=link(bottom,i);
            if (y<GUIDE-PITCH_LINK) break;
            double w=(i&1)==0?5.9:3.45;
            ink.mounted(LINK,50-w/2,y-LINK_HEIGHT/2,w,LINK_HEIGHT,(i&1)==0?7.9:7.4);
        }
        ink.mounted(HOOK,34.5,.3,31,14,9.4);
        ink.mounted(PULL,30,bottom-2.6,40,27.2,10);
    }

    static void crank(InstrumentCanvas ink,double stroke,double pressure) {
        var k=SwitchJoints.crank(stroke);
        ink.pivot(RIM_X,RIM_Y,toDegrees(k.angle()));
        ink.mounted(FLYWHEEL,RIM_X-RIM_RADIUS,RIM_Y-RIM_RADIUS,2*RIM_RADIUS,2*RIM_RADIUS,5.2);
        double pitch=CRANK_RADIUS/22;
        ink.mounted(BRACE,RIM_X-7*pitch,RIM_Y-7*pitch,35*pitch,14*pitch,8.8);
        ink.pop();
        // The bearing circles the rim. The freely rotating grip stays level in the operator's hand.
        ink.mounted(CRANK,k.pinX()-4.3,k.pinY()-6.1+pressure,23.4,12.2,crankHeight(pressure));
        ink.mounted(CROWN,k.pinX()-3.1,k.pinY()-3.1,6.2,6.2,15.9-1.35*pressure);
        ink.elevation(4.4);
        arc(ink,82,21,12,214,109,CREAM);
    }

    /** Glazed pilot in a threaded cup. The housing is stationary throughout the stroke. */
    private static void pilot(InstrumentCanvas ink,Pilot lens,boolean lit) {
        double x=lens.x(),y=lens.y(),cup=lens.radius(),base=lens.base();
        if(ink instanceof WorldInk w && w.close) {
            ink.elevation(base);
            double bed=w.depth();
            ink.elevation(lens.depth());
            double face=w.depth();
            int brass=w.shell.skin().trim();
            w.mould.ring(x,y,cup,cup,bed,.95,face-.67,WorldInk.shade(brass,.49));
            w.mould.ring(x,y,.95*cup,.95*cup,face-.67,.91,face,WorldInk.shade(brass,1.46));
            w.mould.ring(x,y,.865*cup,.865*cup,face,.82,face-.93,0x1d1109);
            w.plane(face-.7);
        } else {
            ink.mounted(CROWN,x-cup,y-cup,2*cup,2*cup,lens.depth()-.05);
            ink.elevation(lens.depth());
        }
        lamp(ink,x,y,lens.glass(),lit);
    }
}
