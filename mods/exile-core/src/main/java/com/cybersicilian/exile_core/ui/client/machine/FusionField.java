package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/** Independent latched containment, funded generation and real outbound FE.
 * A full charged store can still supply cables with the central chamber dark. */
final class FusionField {
    private FusionField() {}

    record Field(int rings,boolean locked,ActivityPulse start,ActivityPulse fuel,boolean powered,
                 ActivityPulse stop,ActivityPulse sent,double delivered) {}

    private static boolean later(@Nullable ActivityPulse event,@Nullable ActivityPulse than) {
        return event!=null && (than==null || event.serial()>than.serial());
    }

    static Field read(ActivityState s,long now) {
        int rings=s.sample.getInt("rings");
        boolean valid=rings>0 && rings<=s.route.limit("rings");
        var stop=s.latest(now,"fusion_stop");
        var start=s.latest(now,"fusion_ignite");
        var work=s.latest(now,"fusion_generate");
        var fuel=s.latest(now,"fusion_fuel");
        var sent=s.latest(now,"fusion_export");
        boolean locked=valid && s.data.getBoolean("lit") && rings==s.data.getInt("lit_rings");
        if (later(start,stop)) stop=null;
        if (!locked || !later(start,stop) || start.value()<=0) start=null;
        if (!locked || !later(fuel,stop) || fuel.count()<=0 || fuel.value()<=0) fuel=null;
        // Zero remaining ticks on the final debit still represents paid time.
        // Never extend it to fill the gap before the next server visit.
        if (!locked || !later(work,stop) || work.count()<1 || work.value()<=0
                || work.count()<work.period() || later(start,work)) work=null;
        if (sent!=null && (sent.count()!=1 || sent.value()<=0)) sent=null;
        // A busy cable can evict the event from the bounded list. There is
        // exactly one other source of paid time, the server's same debit.
        long at=s.sample.getLong("generation_at");
        int funded=s.sample.getInt("generation_ticks");
        long made=s.sample.getLong("generated");
        boolean current=locked && s.status.equals("generating") && at>=0 && at<=now
                && s.sample.contains("generation_at",net.minecraft.nbt.Tag.TAG_LONG)
                && funded>0 && now-at<funded && made>0 && (start==null || at>=start.start());
        if (work!=null) { funded=work.count(); made=work.value(); }
        boolean powered=locked && !s.status.equals("held") && (current || work!=null);
        long rate=s.sample.getLong("rate");
        double load=powered && rate>0?unit((double)made/funded/rate):0;
        return new Field(valid?rings:1,locked,start,fuel,powered,stop,sent,load);
    }

    static CarrierPose draw(@Nullable DriveScene s,ActivityState a,long now,float partial) {
        if (s==null || a.sample.isEmpty()) return CarrierPose.PARKED;
        var r=a.route;
        var f=read(a,now);
        var m=s.mesh;
        var cold=BodyMesh.light(0xff82daff);
        var warm=BodyMesh.light(0xffffbe62);
        var feed=BodyMesh.light(0xff67e7ae);
        var lens=r.at("lens").add(0,0,.48);
        // The fitted receiver mesh and its aperture belong to the facade.
        // Keep both indicators on the upper shoulders, away from the lens centre.
        double bank=a.fill("charge","ignite");
        s.meter(lens.add(-6.12,1,.04),lens.add(-6.12,6,.04),bank,m.frame,cold,.85);
        var port=r.at("power_port").add(8.41,0,6.45);
        long limit=a.sample.getLong("capacity");
        double buffer=limit>0?unit(a.data.getLong("energy")/(double)limit):0;
        s.meter(port.add(0,-5,0),port.add(0,5,0),buffer,m.frame,warm,.9);
        long tritium=a.sample.getLong("tritium");
        for (int i=0;i<f.rings();i++) {
            var valve=r.at("fuel_port").add(-8.38,5.7,3.45*(i-1));
            m.box(i<tritium?feed:m.frame,valve,.44,1.58,2.1);
        }
        if (f.start()!=null) pulse(s,r.run("ignition"),f.start().fraction(now,partial),cold,1);
        if (f.fuel()!=null) {
            double p=f.fuel().fraction(now,partial);
            pulse(s,r.run("tritium"),p,feed,.79);
            var throat=r.run("tritium").at(.45);
            s.wheel(m.shaft,throat.add(0,0,2.4),X,Y,2.6,.64,s.quiet?0:PI*stroke(p,0,.15,.72,1)/2,0);
        }
        if (f.sent()!=null) {
            double q=f.sent().fraction(now,partial);
            pulse(s,r.run("export"),q,warm,.69);
            s.arc(warm,r.at("power_port").add(8.11,0,0),Y,Z,6.12,.47,.19,
                    -.91*PI,PI*1.82*(s.quiet?1:1-q),14);
        }
        double align=f.start()!=null?during(f.start().fraction(now,partial),0,.42):1;
        double release=!f.locked() && f.stop()!=null?1-ease(f.stop().fraction(now,partial)):0;
        double closure=f.locked()?align:release;
        var centre=r.at("plasma");
        double radius=r.limit("plasma_radius");
        // World-time rotation is visible only while an actual generation
        // receipt is live. Consecutive receipts do not restart the arcs.
        double angle=s.quiet || !f.powered()?0:TAU*((now%48)+partial)/48;
        for (int i=0;i<f.rings();i++) {
            var at=centre.add(0,i*r.limit("ring_step"),0);
            double height=r.limit("plasma_half_height");
            for (int quadrant=0;quadrant<4;quadrant++) {
                double t=quadrant*PI/2;
                double d=radius+.32+1.29*(1-closure);
                var anchor=at.add(radial(X,Z,t+PI/4).scale(d));
                s.arc(m.shaft,at,X,Z,d,.75,1.2,t+.26,PI/2-.52,5);
                if (closure>0) s.arc(f.locked()?cold:m.brace,at.add(0,.7,0),X,Z,d,.6,.28,t+.32,
                        closure*(PI/2-.64),4);
                if (i>0) m.rod(m.frame,anchor.add(0,-r.limit("ring_step"),0),anchor,.5);
            }
            if (!f.powered()) continue;
            double amplitude=.58+.42*f.delivered();
            double orbit=radius*(.42+.43*align);
            double half=height*amplitude;
            s.arc(cold.tint(0x729fe4ff),at,X,Z,orbit,.88*half,half,0,TAU,s.detail?32:16);
            for (int d=0;d<(s.detail?2:1);d++) {
                var c=at.add(0,d==0?.22:-.44,0);
                double orbitAt=orbit+(d==0?-.65:.57);
                double drift=(d==0?angle:-angle)+i*.68;
                for (int k=0;k<3;k++) {
                    double initial=drift+k*TAU/3;
                    s.arc(d==0?cold:BodyMesh.light(0xffded6ff),c,X,Z,orbitAt,.61*half,.47*half,initial,1.47,7);
                    s.arc(BodyMesh.light(0xfff8ffff),c.add(0,half*.32,0),X,Z,orbitAt,.42,.28,initial+.94,.5,4);
                }
            }
        }
        // The coil locks against its stops. It is not a wind-driven rotor.
        return CarrierPose.turned(closure*11.25);
    }

    private static void pulse(DriveScene s,PhysicalRoute.Run course,double f,BodyMesh.Finish material,double radius) {
        var tip=course.at(s.quiet?.96:unit(f*1.18));
        var tail=course.at(s.quiet?.04:unit(f*1.18-.23));
        s.mesh.rod(material,tail,tip,radius);
    }
}
