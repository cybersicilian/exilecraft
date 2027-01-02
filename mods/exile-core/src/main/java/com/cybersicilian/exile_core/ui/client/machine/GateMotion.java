package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The payload is already in the world. Neither side ever spawns a proxy
 * entity. A reservation can light the mechanism but cannot confirm a crossing. */
final class GateMotion {
    private GateMotion() {}

    record Transit(ResourceLocation key,double charge,double preparation,int direction,
                   ActivityPulse completed,int decks) {
        boolean active() { return direction!=0 && preparation>=0; }
        boolean arriving() { return completed!=null && completed.type().equals("pad_arrive"); }
    }

    static Transit transit(ActivityState state,long tick,float partial) {
        var sample=state.sample;
        var id=sample.getString("key_item");
        var key=id.isBlank()?null:ResourceLocation.tryParse(id);
        double phase=state.phase(tick,partial);
        int decks=sample.getInt("decks");
        int direction=switch(state.status) {
            case "sending" -> 1;
            case "receiving" -> -1;
            default -> 0;
        };
        double charge=state.fill("charge","limit");
        if (phase<0 || key==null || charge<=0 || sample.getInt("count")<=0 ||
                decks<0 || decks>state.route.limit("decks")) direction=0;
        var departed=state.latest(tick,"pad_depart");
        var arrived=state.latest(tick,"pad_arrive");
        var pulse=departed!=null && (arrived==null || departed.serial()>arrived.serial())?departed:arrived;
        if (pulse!=null && (pulse.count()<=0 || pulse.value()<0 || pulse.from()!=null || pulse.to()!=null)) pulse=null;
        return new Transit(key,charge,phase,direction,pulse,clamp(decks,0,(int)state.route.limit("decks")));
    }

    static CarrierPose pad(@Nullable DriveScene s,ActivityState a,long now,float partial) {
        var r=a.route;
        var job=transit(a,now,partial);
        double lift=r.limit("ring_raise");
        double phase=job.active()?job.preparation():0;
        double seat=stroke(phase,0,.15,.84,1);
        // A whole rotation returns to the lock key. A cancelled request has
        // no phase. The lower surface stays clear of the landing even at rest.
        double angle=360*job.direction()*during(phase,.08,.94);
        double dy=lift+.97*seat;
        var result=new CarrierPose((float)angle,new Vec3(0,dy,0),0,0);
        if (s==null || a.sample.isEmpty()) return result;
        var m=s.mesh;
        var socket=r.at("key");
        if (job.key()!=null) {
            s.item(job.key(),socket,8.35f,false);
            for (int x:new int[]{-1,1}) m.box(m.edge,socket.add(4.65*x,0,0),.65,6.15,1.3);
        }
        var left=socket.add(-5.5,-5.85,-.11);
        s.meter(left,left.add(11,0,0),job.charge(),m.frame,m.edge,.92);
        // Standby states have a different silhouette, even with all animation disabled.
        boolean ready=job.active() || job.completed()!=null || switch(a.status) {
            case "ready","paired","no_bodies","sent","arrived" -> true;
            default -> false;
        };
        if (!ready) {
            int flags=switch(a.status) {
                case "no_key","no_partner","crossed","unloaded" -> 1;
                case "no_beam","far_dark" -> 2;
                default -> 3;
            };
            for (int i=0;i<flags;i++) {
                double x=(i-.5*(flags-1))*2;
                m.box(m.edge,socket.add(x,5.82,0),1.13,.96,.63);
            }
        }
        var landing=r.at("landing");
        var ring=r.at("ring").add(0,dy,0);
        var glow=BodyMesh.light(job.direction()<0 || job.arriving()?0xffa9e5b5:0xff86dffd);
        for (int i=0;i<4;i++) {
            var path=r.run("coil_"+i);
            var post=path.at(1);
            var pin=ring.subtract(post).multiply(1,0,1).normalize();
            var bolt=post.add(pin.scale(3+seat*1.1));
            m.box(m.frame,post.add(0,8.37,0),7.6,.74,5.5);
            m.rod(m.edge,post.add(0,9,0),bolt.add(0,9,0),.51);
            if (job.active()) {
                double t=during(phase,.035*i,.51+.053*i);
                double f=job.direction()<0?1-t:t;
                var at=path.at(f);
                // The rising collar rides the outside, never through the plate.
                if (f>0 && f<1 && !s.quiet && at.y>landing.y+15)
                    s.ring(glow,at,X,Z,8.48,.47,.72);
            }
        }
        if (!job.active() && job.completed()==null) return result;
        double progress=job.completed()==null?phase:job.completed().fraction(now,partial);
        int count=job.completed()==null?a.sample.getInt("count"):job.completed().count();
        boolean down=job.completed()==null?job.direction()<0:job.arriving();
        for (int side=0;side<8;side++) {
            double a0=side*TAU/8+.047;
            s.arc(m.shaft,landing.add(0,.079,0),X,Z,19.4,1.29,.083,a0,.687,4);
            if (side<8*during(phase,0,.77) || job.completed()!=null)
                s.arc(glow,landing.add(0,.139,0),X,Z,19.4,.61,.032,a0,.687,4);
        }
        // Only annotate decks which the server actually counted. Their outlines
        // show capacity without guessing which entity occupies an extension.
        for (int i=0;i<job.decks();i++) {
            var at=r.at("extension_min").add(r.limit("deck_step")*i,.087,0);
            for (double z:new double[]{2,46}) m.box(m.edge,at.add(24,0,z),39,.12,.75);
        }
        int bands=clamp(count,1,3);
        for (int i=0;i<bands;i++) {
            double p=unit((progress-i*.09)/(1-.09*(bands-1)));
            double f=down?1-ease(p):ease(p);
            double radius=job.completed()==null?19.5:19.4-6*p;
            var c=r.run("field").at(s.quiet?.1:f).add(0,.28,0);
            if (s.quiet && i>0) continue;
            var light=glow.tint(job.completed()==null?0x958bdafb:0xc7e0ffef);
            for (int k=0;k<4;k++) s.arc(light,c,X,Z,radius,.53,.39,k*PI/2+.06,1.45,7);
        }
        return result;
    }

    /** A natural window is addressed by its local occupied cell. The normal
     * world renderer owns the rift and the paired lodestone acknowledgement. */
    @Nullable static Vec3 aperture(ActivityState a) {
        if (!a.sample.contains("window",Tag.TAG_LONG) || a.sample.getString("reach").isBlank()) return null;
        var r=a.route;
        var w=PhysicalRoute.cell(BlockPos.of(a.sample.getLong("window")));
        var min=r.at("window_min");
        var max=r.at("window_max");
        return w.x>min.x && w.y>min.y && w.z>min.z && w.x<max.x && w.y<max.y && w.z<max.z?w:null;
    }

    static CarrierPose rift(@Nullable DriveScene s,ActivityState a,long now,float partial) {
        var r=a.route;
        var window=aperture(a);
        var cross=a.latest(now,"rift_cross");
        boolean confirmed=cross!=null && cross.count()>0 && cross.value()>=0 && cross.from()!=null &&
                PhysicalRoute.cell(cross.from()).equals(window);
        boolean locked=window!=null && a.status.equals("ready") && a.sample.getLong("cost")>0 &&
                a.sample.getLong("charge")>=a.sample.getLong("cost");
        double fraction=confirmed?cross.fraction(now,partial):0;
        double release=confirmed?stroke(fraction,0,.29,.49,1):0;
        var dial=r.at("astrolabe");
        var sight=window==null?dial:window;
        double angle=window==null?0:toDegrees(atan2(sight.y-dial.y,sight.x-dial.x));
        var result=CarrierPose.turned(angle+360*ease(fraction));
        if (s==null || a.sample.isEmpty()) return result;
        var m=s.mesh;
        var band=BodyMesh.light(0xff9ed9d3);
        double charge=a.fill("charge","limit");
        s.arc(m.frame,dial.add(0,0,3.1),X,Y,9.7,.9,.88,-.75*PI,1.5*PI,22);
        s.arc(band,dial.add(0,0,3.64),X,Y,9.7,.52,.31,-.75*PI,1.5*PI*charge,22);
        if (window!=null) {
            var axis=sight.subtract(dial).normalize();
            var u=Y.cross(axis).normalize();
            var v=axis.cross(u);
            var c=dial.add(0,0,4.9);
            s.ring(m.edge,c,u,v,6.8,.63,.73);
            s.ring(m.shaft,c,radial(X,Y,toRadians(angle)),Z,4.9,.65,.98);
            m.rod(m.brace,c,c.add(axis.scale(7.7)),.58);
        }
        for (int i=0;i<4;i++) {
            var anchor=r.at("anchor_"+i);
            var run=r.run("conductor_"+i);
            double engagement=locked?1-release:0;
            var at=anchor.add(0,1+3*engagement,0);
            for (int j=0;j<4;j++) {
                double theta=j*PI/2;
                var outward=radial(X,Z,theta);
                var side=Y.cross(outward);
                var p=at.add(outward.scale(8.68-.29*engagement));
                s.block(m.shaft,p,Y.scale(.82),side.scale(3),outward.scale(-.33));
                if (locked || confirmed)
                    s.block(band,p.add(outward.scale(.36)),Y.scale(.19),side.scale(2.18),outward.scale(-.06));
            }
            if (confirmed && !s.quiet) {
                var dot=run.at(ease(fraction));
                m.box(band,dot,1.21,1.8,1.21);
            }
        }
        if (locked || confirmed) {
            var origin=r.at("window_min");
            double w=r.limit("width"),h=r.limit("height");
            for (int k=0;k<4;k++) {
                double x=(k+.5)*w/4;
                var dog=origin.add(x,h+1.16+1.82*(1-release),r.limit("pitch")+.62);
                m.box(m.shaft,dog,9.5,2.24,1.17);
                m.box(confirmed?band:m.edge,dog.add(0,0,.74),5.67,.44,.38);
            }
            // Frame corners register to the real rift. No opaque portal overlay.
            var c=sight.add(0,0,8.18);
            for (int k=0;k<4;k++) s.arc(confirmed?band:m.brace,c,X,Y,5.3+release*1.2,.37,.26,k*PI/2+.41,.75,4);
        }
        return result;
    }
}
