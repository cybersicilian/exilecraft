package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorkingBook.*;
import static java.lang.Math.*;

import net.minecraft.world.phys.Vec3;

/** Through-pinned timber crank, four taut straps, and a single articulated tray.
 * The tray itself is the original woven carrier model drawn by FormedBodyRenderer. */
final class SieveRig {
    private SieveRig() {}

    static void draw(BodyMesh m,Sieve s,DrivenPose pose,@javax.annotation.Nullable SieveDrive mount) {
        for (int side=0;side<2;side++) for (int end=0;end<2;end++) {
            var lower=new Vec3(side==0?s.rear().x:s.front().x,s.rear().y,end==0?s.rear().z:s.front().z);
            var top=new Vec3(lower.x,s.ceiling(),lower.z);
            var foot=pose.tray(lower);
            var endStop=top.add((side==0?-1:1)*s.bracket(),.014,0);
            m.bar(m.shaft,endStop,top,.052,.085);
            m.rod(m.brace,top,foot,.014);
            m.axle(m.edge,top,top.z-.044,top.z+.044,.036);
            if(m.detail) {
                // Lashings stay on their rope, including the two half strokes.
                var along=foot.subtract(top).normalize();
                var leather=m.shaft.dim(.80);
                m.rod(leather,top.add(along.scale(.019)),top.add(along.scale(.062)),.022);
                m.rod(leather,foot.add(along.scale(-.069)),foot.add(along.scale(-.019)),.022);
                m.rod(m.brace,foot.add(along.scale(-.048)),foot.add(along.scale(-.041)),.0235);
                var collar=top.add(0,0,.05);
                m.axle(m.brace,collar,collar.z-.007,collar.z+.01,.014);
            }
        }
        var a=s.axle();
        var pin=pose.eccentric();
        var eye=pose.eye();
        double z=s.joint().z,t=pose.turn()*PI*2;
        var hub=new Vec3(a.x,a.y,z);
        var grip=hub.add(sin(t)*s.handle(),-cos(t)*s.handle(),0);
        // From post to operator: bearing, back cheek, eccentric pin, pitman,
        // front cheek, and the separate hand grip. Nothing leaves the support.
        m.axle(m.shaft,a,a.z-.037,z-.064,.099);
        m.axle(m.edge,a,z-.066,z-.033,.085);
        m.axle(m.brace,a,z-.039,z-.025,.058);
        m.axle(m.shaft,a,z-.042,z+(mount==null?.052:.026),.033);
        m.bar(m.frame,hub.add(0,0,-.035),pin.add(0,0,-.035),.075,.035);
        m.axle(m.edge,pin,z-.054,z+(mount==null?.044:.023),.024);
        m.axle(m.edge,eye,s.front().z-.015,z+.019,.023);
        m.bar(m.shaft,eye,pin,.042,.018);
        if (m.detail) {
            m.bar(m.brace,eye.add(0,0,.010),pin.add(0,0,.010),.017,.004);
            m.axle(m.edge,eye,z-.011,z+.016,.037);
            m.axle(m.brace,eye,z+.014,z+.024,.021);
            m.axle(m.edge,pin,z-.015,z+.015,.037);
        }
        if (mount!=null) {
            m.axle(m.brace,hub,z+.012,z+.029,.040);
            mount.draw(m,s,pose);
            return;
        }
        m.bar(m.edge,hub.add(0,0,.032),grip.add(0,0,.032),.054,.026);
        m.axle(m.brace,hub,z+.016,z+.053,.046);
        m.axle(m.edge,hub,z+.052,z+.063,.021);
        m.axle(m.edge,grip,z+.012,z+.061,.031);
        m.axle(m.frame,grip,z+.051,z+.091,.046);
        m.axle(m.brace,grip,z+.089,z+.097,.039);
        if (m.detail) {
            m.axle(m.brace,grip,z+.055,z+.061,.048);
            m.axle(m.shaft,grip,z+.078,z+.083,.047);
        }
    }

    /** Additional wire lies on the woven borders, never across the apertures.
     * Move the entire insert with the carrier, including a parked half-turn. */
    static void insert(BodyMesh m,Sieve s,DrivenPose pose,@javax.annotation.Nullable BodyMesh.Finish wire) {
        if (wire==null) return;
        var w=s.weave();
        var c=pose.tray(w.centre());
        double x=w.pitchX()*w.columns(),z=w.pitchZ()*w.rows();
        double thickness=min(.009,min(w.pitchX()-w.gapX(),w.pitchZ()-w.gapZ())*.55);
        for (int i=0;i<=w.columns();i++) {
            if (m.detail || i==0 || i==w.columns())
                m.box(wire,c.add(w.pitchX()*i-x/2,thickness*.5,0),thickness,thickness,z+thickness);
        }
        for (int j=0;j<=w.rows();j++) {
            m.box(wire,c.add(0,thickness*.45,w.pitchZ()*j-z/2),x,thickness*.90,thickness);
        }
    }

    static void bracket(BodyMesh m,WorkingParts.Catch rack) {
        // A split hoop on a saddle under the rear beam holds the actual vessel.
        var c=rack.vessel();
        m.box(m.frame,c.add(0,-.139,0),.303,.031,.258);
        for (int side=-1;side<=1;side+=2) {
            var foot=c.add(side*.131,-.141,-.110);
            var hook=c.add(side*.131,.145,-.175);
            m.rod(m.shaft,foot,hook,.014);
            m.box(m.brace,hook,.061,.045,.055);
            m.box(m.edge,c.add(side*.141,-.065,0),.022,.041,.244);
        }
        m.box(m.edge,c.add(0,-.065,.116),.286,.040,.019);
    }

    /** Only the received paid stack can cross the moving weave. The next input
     * stays in its own bed until recovery, and the catch shows actual tray stock. */
    static void contents(BodyMesh m,Sieve s,DrivenPose pose,WorkingParts.Load load,double part,boolean recovering) {
        var feed=load.input();
        // The real table is rendered exactly once by the material pass, after
        // subtracting quantities already handed to the player or a port.
        if (feed==null) return;
        int chips=min(s.weave().capacity(),min(m.detail?27:6,min(load.count(),12)*3));
        for (int i=0;i<chips;i++) {
            var g=grain(s,pose,i,part,recovering);
            if (g==null) continue;
            double d=g.radius()*2;
            m.box(feed,g.at(),d,d,d);
        }
    }

    record Grain(Vec3 at,double radius) {}

    /** Each grain starts on a horizontal strip, rolls to its own opening, then clears
     * the moving weave before falling free. Repeating a stopped pose is idempotent. */
    static Grain grain(Sieve s,DrivenPose pose,int i,double part,boolean recovering) {
        var w=s.weave();
        var first=w.centre();
        int ix=i/w.rows(), iz=i%w.rows();
        int col=(ix%2==0?1:-1)*((ix+1)/2);
        int row=(iz%2==0?1:-1)*((iz+1)/2);
        double x=first.x+col*w.pitchX();
        double z=first.z+row*w.pitchZ();
        // Half of an odd capacity (rounded down) visits each release once.
        int n=w.capacity();
        double when=w.release()+w.spread()*((i*(n/2))%n)/max(1,n-1);
        double u=recovering?(part-when)/w.fall():-1;
        if (u>=1) return null;
        double small=min(.013,w.clearance()*.54);
        if (u<0) {
            double drift=recovering?smooth(1+(part-when)/min(w.release(),.088)):0;
            double size=min(.022+.005*(i%3),min(w.pitchX(),w.pitchZ())*.40);
            double r=size+(small-size)*drift;
            double toss=recovering?.019*pow(sin((pose.turn()+i*.061)*PI*2),2)*smooth(part/w.release())*(1-drift):0;
            var rest=new Vec3(x,first.y+r+toss,z-w.pitchZ()*.5*(1-drift));
            return new Grain(pose.tray(rest),r);
        }
        double top=first.y+small;
        double drop=top-s.drawer().y-.04;
        double y=top-drop*u*u;
        double release=min(.94,sqrt((.055+2*small)/drop));
        double follow=1-smooth((u-release)/(1-release));
        return new Grain(new Vec3(x+pose.slide()*follow,y+pose.rise()*follow,z),small);
    }

    private static double smooth(double u) {
        u=clamp(u,0,1);
        return u*u*(3-2*u);
    }
}
