package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Inboard drive. The face module owns the outside handle, clearance and hit area.
 * Only confirmed mounts on this controller can reach the shaft. The face side
 * of a clutch is idle unless its own module turns. */
record SieveDrive(List<Inlet> inlets) {
    record Inlet(Vec3 center,Direction side) {}

    static Inlet local(Vec3 center,Direction side,int turn) {
        for (int i=0;i<(turn&3);i++) {
            center=new Vec3(center.z,center.y,1-center.x);
            side=side.getCounterClockWise();
        }
        return new Inlet(center,side);
    }

    static SieveDrive find(FormedMasterBlockEntity master,WorkingBook.Sieve s) {
        var ports=new ArrayList<Inlet>();
        var level=master.getLevel();
        if (level!=null) for (var offset:master.frameOffsets()) {
            var at=master.getBlockPos().offset(offset);
            if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !part.masterPos().equals(master.getBlockPos())) continue;
            var rack=part.rack();
            for (var side:rack.faces()) {
                Role role=rack.role(side);
                if ((role!=Role.CRANK && role!=Role.SHAFT) || !side.getAxis().isHorizontal()) continue;
                var port=local(Vec3.atCenterOf(offset),side,master.rotation());
                if (floor(port.center.y)==floor(s.axle().y) && floor(port.center.z)==floor(s.axle().z))
                    ports.add(port);
            }
        }
        return new SieveDrive(List.copyOf(ports));
    }

    void draw(BodyMesh m,WorkingBook.Sieve s,DrivenPose pose) {
        var a=s.axle();
        double plane=s.gearPlane();
        var top=new Vec3(floor(a.x)+.5,floor(a.y)+.5,plane);
        var lower=new Vec3(a.x,a.y,plane);
        m.axle(m.edge,a,plane-.016,a.z-.022,.037);
        if (inlets.isEmpty()) return;
        boolean cross=false;
        for (var port:inlets) {
            var c=port.center;
            var journal=c.relative(port.side,.5);
            var inner=c.relative(port.side,.405);
            m.rod(m.shaft,journal,inner,.034);
            m.taper(m.brace,inner,inner.relative(port.side.getOpposite(),.032),.057,.048);
            m.rod(m.edge,inner,c,.024);
            m.box(m.brace,c,.102,.102,.102);
            if (abs(c.x-top.x)>.01) {
                // The transverse rod runs behind the rear hangers and above the material.
                double z=s.rear().z-.081;
                m.axle(m.shaft,c,min(z,c.z),max(z,c.z),.022);
                var joint=new Vec3(c.x,c.y,z);
                var corner=new Vec3(top.x,top.y,z);
                m.rod(m.edge,joint,corner,.022);
                m.box(m.brace,joint,.071,.071,.071);
                m.box(m.brace,corner,.071,.071,.071);
                cross=true;
            }
        }
        // The upper shaft always reaches the centre bearing, including when
        // the two opposite inlets and the transverse link are both installed.
        double end=floor(top.z)+.5;
        double start=cross?min(plane-.018,s.rear().z-.081):plane-.018;
        m.axle(m.shaft,top,min(start,end),max(plane+.018,end),.026);
        double radius=top.distanceTo(lower)/2;
        if (radius<.045 || radius>.145) return;
        double line=atan2(top.y-a.y,top.x-a.x);
        double angle=pose.turn()*PI*2;
        wheel(m,lower,radius,line+angle);
        wheel(m,top,radius,line+PI+PI/10-angle);
    }

    /** Equal pitch wheels. Half-pitch offset on the mating gear puts each tooth in a gap. */
    private static void wheel(BodyMesh m,Vec3 c,double r,double angle) {
        m.axle(m.shaft,c,c.z-.018,c.z+.018,r*.84);
        m.axle(m.edge,c,c.z-.023,c.z+.023,r*.49);
        if (!m.detail) return;
        for (int i=0;i<10;i++) {
            double t=angle+i*2*PI/10,dx=cos(t)*r,dy=sin(t)*r;
            m.bar(m.frame,c.add(.78*dx,.78*dy,0),c.add(1.095*dx,1.095*dy,0),r*.21,.032);
        }
    }
}
