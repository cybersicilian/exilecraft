package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.BirdsEye;

/** Town framing in GUI pixels. The post's legal focus is independent of panel width and lens shift. */
final class TownCamera {
    static final float ANGLE=225, TILT=38;
    static final double SURVEY_SCALE=scale(BirdsEye.MAX_PITCH);
    private static final double STREET=48, PLAN=70;

    private TownCamera() {}

    static ZoneFrame open(double x, double z) {
        return street(x,z,ANGLE,BirdsEye.START_LIFT,BirdsEye.START_PITCH);
    }

    /** Preserve pixels per block across the focal plane when changing elevation and focal length. */
    static ZoneFrame street(double x,double z,float heading,double lift,float fromTilt) {
        double rise=lift*Math.sin(Math.toRadians(TILT))/Math.sin(Math.toRadians(fromTilt));
        return new ZoneFrame(x,z,BirdsEye.clampLift(rise*scale(TILT)/scale(BirdsEye.MAX_PITCH)),heading,TILT);
    }

    /** Ease into the wider survey lens as the player tilts overhead. */
    static double angle(float pitch) {
        double t=Math.clamp((pitch-55.0)/(BirdsEye.MAX_PITCH-55),0,1);
        return STREET+(PLAN-STREET)*t*t*(3-2*t);
    }

    static double scale(float pitch) { return 1/Math.tan(Math.toRadians(angle(pitch)*.5)); }

    /** Optical axis. Only the final camera location moves, never the centre used for orders or range. */
    static ZoneFrame compose(ZoneFrame focus,TownFrame desk) {
        double heading=Math.toRadians(focus.yaw());
        double distance=focus.lift()/Math.sin(Math.toRadians(focus.pitch()));
        double shift=distance*desk.side()/(Math.max(1,desk.height())*scale(focus.pitch()));
        return new ZoneFrame(focus.x()-Math.cos(heading)*shift,focus.z()-Math.sin(heading)*shift,
                focus.lift(),focus.yaw(),focus.pitch());
    }

    /** Return to a diagonal above the same ground, keeping the current horizontal scale. */
    static ZoneFrame turn(ZoneFrame view,int direction) {
        int side=Math.floorMod(Math.round((view.yaw()-ANGLE)/90)+direction,4);
        double lift=view.lift()*Math.sin(Math.toRadians(TILT))/Math.sin(Math.toRadians(view.pitch()))
                *scale(TILT)/scale(view.pitch());
        return new ZoneFrame(view.x(),view.z(),BirdsEye.clampLift(lift),(ANGLE+side*90)%360,TILT);
    }
}
