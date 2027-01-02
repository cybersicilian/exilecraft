package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** A local pointing direction, already inverse-turned by SkySight. The
 * cylindrical mount has stops. A gimballed mirror takes up the remaining arc. */
final class SkyOptics {
    private SkyOptics() {}

    record Bearing(double azimuth,double elevation,Vec3 ray) {
        @Nullable static Bearing from(CompoundTag sample) {
            if (sample.getString("target").isBlank() || !sample.contains("azimuth",Tag.TAG_FLOAT)
                    || !sample.contains("elevation",Tag.TAG_FLOAT)) return null;
            double az=sample.getFloat("azimuth"),el=sample.getFloat("elevation");
            if (!Double.isFinite(az) || !Double.isFinite(el) || abs(az)>180 || el<0 || el>90) return null;
            var toward=radial(Z,X,toRadians(az));
            return new Bearing(az,el,radial(toward,Y,toRadians(el)));
        }
    }

    static Vec3 mirror(Vec3 toTarget,Vec3 toReceiver) {
        var sum=toTarget.normalize().add(toReceiver.normalize());
        return sum.lengthSqr()<1.e-6?Vec3.ZERO:sum.normalize();
    }

    /** The face of the receiver has two visible trunnions. Edge-on reflection
     * uses the straight optical path and leaves the objective uncovered. */
    static void reflector(DriveScene s,Vec3 at,Vec3 normal,double radius) {
        if (normal.lengthSqr()<.5) return;
        var m=s.mesh;
        var u=(abs(normal.y)>.92?Z:Y).cross(normal).normalize();
        var v=normal.cross(u);
        s.ring(m.edge,at,u,v,radius,.38,.47);
        var silver=m.brace.tint(0xffd8e7e9);
        int sectors=s.detail?16:8;
        for (int j=0;j<sectors;j++) {
            var a=radial(u,v,j*TAU/sectors).scale(radius-.18);
            var b=radial(u,v,(j+1)*TAU/sectors).scale(radius-.18);
            m.quad(silver,at.add(a.scale(.11)),at.add(a),at.add(b),at.add(b.scale(.11)));
            m.quad(m.shaft,at.add(b.scale(.11)),at.add(b),at.add(a),at.add(a.scale(.11)));
        }
        for (int sign:new int[]{-1,1}) {
            var pin=at.add(u.scale(radius*sign));
            m.rod(m.shaft,pin,pin.add(u.scale(.72*sign)),.31);
        }
    }

    static CarrierPose draw(@Nullable DriveScene s,ActivityState a,long now,float partial) {
        var path=a.route;
        var state=a.sample;
        boolean blocked=switch(a.status) {
            case "roof","covered","blocked","unloaded","obstructed","held","day" -> true;
            default -> false;
        };
        var aim=blocked?null:Bearing.from(state);
        double yaw=aim==null?0:IEEEremainder(aim.azimuth()-180,360);
        // Choose the same stop either side of the azimuth wrap at south.
        double stop=path.limit("swing_deg");
        yaw=clamp(yaw,-stop,stop)*ease((180-abs(yaw))/28);
        var pose=CarrierPose.turned(yaw);
        if (s==null) return pose;
        var m=s.mesh;
        var pivot=path.at("pivot");
        double turn=toRadians(yaw);
        var objective=path.at("objective").subtract(pivot).yRot((float)turn).add(pivot);
        var ocular=path.at("ocular").subtract(pivot).yRot((float)turn).add(pivot);
        var axis=objective.subtract(ocular).normalize();
        var side=axis.cross(Y).normalize();
        var up=side.cross(axis);
        var recorded=a.latest(now,"sky_record");
        double phase=recorded!=null?recorded.fraction(now,partial):-1;
        double opening=aim==null?0:recorded==null?.45:.5+.5*stroke(phase,0,.14,.55,.72);
        double focal=aim==null?0:unit(aim.elevation()/90);
        var pin=objective.add(axis.scale(4.34));
        var first=objective.add(axis.scale(.24));
        s.ring(m.frame,first,side,up,4.88,.65,.63);
        for (int i=0;i<8;i++) {
            var r=radial(side,up,i*PI/4);
            var t=r.cross(axis);
            double w=2.2-1.81*opening;
            var leaf=first.add(r.scale(4.56-w)).add(axis.scale(.48+.059*i));
            s.block(m.shaft,leaf,r.scale(w),t.scale(.96+.56*opening),axis.scale(-.076));
        }
        // A protected yoke supports the steering mirror. No exposed beam
        // when there is no sky target.
        if (aim!=null) {
            var normal=mirror(aim.ray(),axis.scale(-1));
            reflector(s,pin,normal,3.39);
            var hinge=(abs(normal.y)>.92?Z:Y).cross(normal).normalize();
            for (int sign:new int[]{-1,1}) {
                var root=first.add(side.scale(sign*4.84));
                var end=pin.add(hinge.scale(sign*4.05));
                if (normal.lengthSqr()>.5) m.rod(m.edge,root,end,.24);
            }
        }
        var tip=ocular.subtract(axis.scale(1.41+focal*3.12));
        m.rod(m.shaft,ocular,tip,1.79);
        s.ring(m.edge,tip,side,up,1.8,.47,.83);
        if (s.detail) {
            var tooth=ocular.add(side.scale(2.74));
            s.wheel(m.edge,tooth,axis,up,1.25,.77,TAU*focal,10);
            s.wheel(m.edge,path.at("plate").add(0,.57,0),X,Z,4.2,.61,-turn,20);
        }
        orbits(s,a,partial);
        if (recorded!=null) record(s,a,recorded,phase);
        return pose;
    }

    private static void orbits(DriveScene s,ActivityState a,float partial) {
        var m=s.mesh;
        var level=s.master.getLevel();
        int moon=a.sample.contains("moon",Tag.TAG_INT)?floorMod(a.sample.getInt("moon"),8):level.getMoonPhase();
        double time=floorMod(level.getDayTime(),24000L)+(s.quiet?0:partial);
        double clock=time/24000;
        var lower=a.route.at("orrery");
        var upper=a.route.at("orrery_upper");
        m.rod(m.frame,lower,upper.add(0,.92,0),.42);
        for (int i=0;i<2;i++) {
            var bearing=i==0?lower:upper;
            double rad=a.route.limit(i==0?"lower_orbit":"upper_orbit");
            double theta=TAU*(i==0?clock:(moon+clock)/8);
            var satellite=bearing.add(radial(X,Z,theta).scale(rad));
            s.ring(m.shaft,bearing.add(0,-.43,0),X,Z,rad,.25,.29);
            m.rod(m.edge,bearing,satellite,.17);
            var mat=i==0?m.edge:m.brace.dim(.48+.52*abs(cos(moon*PI/8)));
            m.rod(mat,satellite.add(0,-.57,0),satellite.add(0,.57,0),.62);
        }
    }

    private static void record(DriveScene s,ActivityState a,ActivityPulse record,double t) {
        var plate=a.route.at("exposure");
        var needle=a.route.run("stylus");
        var m=s.mesh;
        double advance=stroke(t,0,.2,.83,1);
        double line=s.quiet?1:during(t,.21,.77);
        var tip=needle.at(line).add(0,.49*(1-advance),0);
        m.box(m.brace,plate.add(0,.12,-1.45*(1-advance)),7.5,.31,4.6);
        m.rod(m.edge,plate.add(0,3.4,3),tip,.13);
        m.rod(m.shaft,needle.at(0).add(0,-.02,0),needle.at(line).add(0,-.02,0),.071);
        if (record.item()!=null && record.count()>0 && t>=.77)
            s.item(record.item(),plate.add(0,.68,2*during(t,.77,1)),2.74f,true);
    }
}
