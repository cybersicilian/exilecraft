package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import javax.annotation.Nullable;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** One angular displacement drives both sides of the bevel. The native bearing
 * is kept in the world. No flour, shaft load or millstone is assumed. */
final class WindTransmission {
    private WindTransmission() {}

    record Reading(double rpm,double degrees,int cloth,double brake,double pressure,int towers,double extension) {}

    /** The integral of a signed, piecewise-linear speed. The shaft has four
     * distinct turns per mesh repeat, so keep four before reducing the angle. */
    static double travel(double ticks,double fromRpm,double rpm,int ramp) {
        double ramped=min(ticks,ramp);
        double speed=ramp==0?rpm:fromRpm+(rpm-fromRpm)*ramped/ramp;
        return .3*(ramped*(fromRpm+speed)*.5+(ticks-ramped)*rpm);
    }

    static Reading read(ActivityState state,long now,float partial) {
        var data=state.data;
        var sample=state.sample;
        var settings=data.getCompound("machine_settings");
        boolean signed=sample.contains("start",Tag.TAG_LONG) && sample.contains("angle",Tag.TAG_DOUBLE)
                && sample.contains("rpm",Tag.TAG_FLOAT) && sample.contains("from_rpm",Tag.TAG_FLOAT);
        int cloth=floorMod(signed?sample.getInt("cloth"):settings.getInt("cloth"),3);
        boolean brake=signed?state.status.equals("brake"):settings.getInt("run")==1;
        double rpm=signed?sample.getFloat("rpm"):data.getFloat("rpm");
        long start=signed?sample.getLong("start"):0;
        double origin=signed?sample.getDouble("angle"):0;
        int ramp=signed?sample.getInt("ramp"):0;
        double last=signed?sample.getFloat("from_rpm"):0;
        // Legacy worlds only carry the last generated speed and period.
        if (!signed && (rpm<=0 || brake || cloth==2 || data.getInt("period")<=0)) rpm=0;
        if (start>now || start<0 || !Double.isFinite(origin) || !Double.isFinite(last)
                || !Double.isFinite(rpm) || ramp<0 || ramp>1200 || !Float.isFinite(partial)) {
            start=now; origin=last=rpm=0; ramp=0; partial=0;
        }
        double age=now-start+clamp(partial,0,1);
        double angle=(origin+travel(age,last,rpm,ramp))%1440;
        double fraction=ramp==0?1:unit(age/ramp);
        double speed=last+(rpm-last)*fraction;
        double wind=sample.getFloat("wind");
        double pressure=abs(speed)<.0001?0:unit(signed && Double.isFinite(wind)?wind*.5:abs(speed)/16.);
        int towers=clamp(sample.getInt("tower"),0,(int)state.route.limit("tower_sections"));
        double ext=data.getFloat("signature_scale");
        double radius=state.route.limit("radius");
        double frame=state.route.limit("frame_step")/radius;
        double maxScale=1+frame*state.route.limit("frames");
        if (signed && sample.contains("sails",Tag.TAG_INT)) ext=1+frame*sample.getInt("sails");
        return new Reading(speed,angle,cloth,brake?ease(min(1,fraction*3)):0,pressure,towers,
                Double.isFinite(ext)?clamp(ext,1,maxScale):1);
    }

    static CarrierPose draw(@Nullable DriveScene s,ActivityState a,long now,float partial) {
        var r=a.route;
        var wind=read(a,now,partial);
        if (s==null) return CarrierPose.turned(wind.degrees());
        var m=s.mesh;
        double angle=s.quiet?0:toRadians(wind.degrees());
        var hub=r.at("hub");
        var wheel=r.at("brake_wheel");
        var crown=r.at("wallower");
        var junction=r.at("shaft");
        var spur=r.at("spur").add(0,wind.towers()*r.limit("tower_step"),0);
        // Segments stop at the retained Create bearing's two faces.
        m.rod(m.frame,wheel.add(0,0,-1.3),junction.add(0,0,-8),1.08);
        m.rod(m.frame,junction.add(0,0,8),hub.add(0,0,3.4),1.84);
        m.rod(m.shaft,hub.add(0,0,-2.47),hub.add(0,0,2.47),4.94);
        m.rod(m.edge,hub.add(0,0,2.52),hub.add(0,0,3.01),2.98);
        var canvas=new BodyMesh.Finish(ResourceLocation.fromNamespaceAndPath("exile_core",
                "textures/formed/hearth/rawhide_panel.png"),0xfffff7e5,s.light);
        for (int i=0;i<4;i++) sail(s,wind,canvas,hub,angle+i*PI/2,r.limit("radius")*wind.extension());
        double rate=r.limit("wheel_radius")/r.limit("wallower_radius");
        // X,Z is a leftward turn about +Y. The half tooth interleaves the cogs.
        double other=PI/16-rate*angle;
        s.wheel(m.frame,wheel,X,Y,r.limit("wheel_radius"),.49,angle,20);
        s.wheel(m.frame,crown,X,Z,r.limit("wallower_radius"),.48,other,16);
        var shaftEnd=spur.add(0,-1.8,0);
        m.rod(m.frame,crown.add(0,.25,0),shaftEnd,1.15);
        var key=radial(X,Z,other).scale(1.13);
        m.rod(m.edge,crown.add(key).add(0,-.35,0),spur.add(key),.17);
        // The two shaft bearings are seated at the actual floor bores.
        for (int j=0;j<=1+wind.towers();j++) {
            var ring=r.at("upright").add(0,j*r.limit("tower_step")-1,0);
            s.ring(m.shaft,ring,X,Z,2.44,1.98,2.09);
            s.ring(m.edge,ring.add(0,1.08,0),X,Z,1.72,.56,.26);
        }
        s.wheel(m.frame,spur,X,Z,r.limit("spur_radius")*.9,1.25,other,20);
        var anchor=r.run("brake").at(0);
        var shoe=r.at("brake_shoe").add(0,1.14*(1-wind.brake()),0);
        m.rod(m.shaft,anchor.add(-1.81,0,0),shoe.add(-1.81,0,0),.35);
        m.box(m.frame,shoe,4.45,.97,1.36);
        m.box(m.brace,shoe.add(0,-.79,0),3.68,.59,.94);
        m.bar(m.edge,shoe.add(1.9,0,0),anchor.add(4,.49,0),.44,.73);
        return CarrierPose.replaced();
    }

    /** The frame tapers inside the approved swept disc. Reefing winds the
     * remaining sheet onto the spar. Three sewn panels share their edge pins. */
    private static void sail(DriveScene s,Reading wind,BodyMesh.Finish cloth,Vec3 centre,double theta,double radius) {
        var m=s.mesh;
        var ray=radial(X,Y,theta);
        var chord=ray.cross(Z);
        double reach=radius-.24;
        double width=min(radius*.192,17.6);
        double tip=sqrt(reach*reach-pow(width+1.62,2));
        double foot=radius*.17;
        s.block(m.frame,centre.add(ray.scale((4.48+reach)*.5)),ray.scale((reach-4.48)*.5),
                chord.scale(-1.34),Z.scale(1.33));
        var mast=centre.add(chord.scale(width+1.05));
        s.block(m.frame,mast.add(ray.scale((foot+tip)*.5)),ray.scale((tip-foot)*.5),chord.scale(-.49),Z.scale(.51));
        for (int j=0;j<=(s.detail?4:2);j++) {
            double t=j/(s.detail?4.:2.);
            var at=centre.add(ray.scale(foot+(tip-foot)*t)).add(0,0,-.38);
            m.rod(m.shaft,at.add(chord),at.add(chord.scale(width+1.07)),.39);
        }
        double payout=switch(wind.cloth()) {case 1->1;case 2->0;default->.57;};
        double roll=1.45-.88*payout;
        var start=centre.add(chord.scale(1.27)).add(0,0,.63);
        m.rod(cloth,start.add(ray.scale(foot)),start.add(ray.scale(tip)),roll);
        if (s.detail) for (int j=0;j<=4;j++) {
            var tie=start.add(ray.scale(foot+(tip-foot)*j*.25));
            m.rod(m.edge,tie.subtract(ray.scale(.24)),tie.add(ray.scale(.24)),roll+.07);
        }
        if (payout==0) return;
        var origin=centre.add(chord.scale(1.31)).add(0,0,.52);
        int sections=s.detail?5:2;
        var last=origin;
        for (int j=1;j<=sections;j++) {
            double t=j/(double)sections;
            var edge=origin.add(chord.scale(t*width*payout)).add(0,0,
                    (s.quiet?.3:1.44)*wind.pressure()*4*t*(1-t)*payout);
            var a=last.add(ray.scale(foot));
            var b=edge.add(ray.scale(foot));
            var c=edge.add(ray.scale(tip));
            var d=last.add(ray.scale(tip));
            var mat=new BodyMesh.Finish(cloth.art(),(j-1.)/sections,0,1./sections,1,cloth.colour(),s.light);
            m.quad(mat,a,b,c,d);
            m.quad(mat,d,c,b,a);
            last=edge;
        }
        m.rod(m.brace,last.add(ray.scale(foot)),last.add(ray.scale(tip)),.26);
        if (payout<1) for (double d:new double[]{foot,tip})
            m.rod(m.edge,last.add(ray.scale(d)),mast.add(ray.scale(d)),.19);
    }
}
