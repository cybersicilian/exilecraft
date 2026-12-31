package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorkingBook.*;
import static java.lang.Math.*;

import net.minecraft.world.phys.Vec3;

/**
 * One physical position in model coordinates. No independent animation timers. The
 * suspension is a parallel four-bar driven by one crank, not a second sliding mesh.
 */
record DrivenPose(double turn,double slide,double rise,Vec3 eccentric,Vec3 eye) {
    static DrivenPose of(Site site,double turn) {
        if (site.drive() instanceof Sieve s) return sieve(s,turn);
        double q=turn-floor(turn);
        return new DrivenPose(q,q==0 ? 0 : site.swing()/16*(.5-.5*cos(q*2*PI)),0,Vec3.ZERO,Vec3.ZERO);
    }

    static DrivenPose sieve(Sieve s,double turn) {
        double q=turn-floor(turn),theta=q*2*PI;
        var pin=new Vec3(s.axle().x+sin(theta)*s.eccentric(),
                s.axle().y-cos(theta)*s.eccentric(),s.joint().z);
        // Constrain the wrist simultaneously by hanger length and connecting-rod
        // length. Select the lower intersection, which passes through rest at zero.
        double rope=s.rope(),rod=s.rod();
        var joint=s.joint();
        if (q==0) return new DrivenPose(0,0,0,pin,joint);
        double x=pin.x-joint.x,y=pin.y-joint.y-rope,d=hypot(x,y);
        double along=(rope*rope-rod*rod+d*d)/(2*d);
        double below=sqrt(max(0,rope*rope-along*along));
        double dx=(x*along+y*below)/d,dy=rope+(y*along-x*below)/d;
        return new DrivenPose(q,dx,dy,pin,joint.add(dx,dy,0));
    }

    Vec3 tray(Vec3 point) { return point.add(slide,rise,0); }
    float pixels() { return (float)(slide*16); }
}
