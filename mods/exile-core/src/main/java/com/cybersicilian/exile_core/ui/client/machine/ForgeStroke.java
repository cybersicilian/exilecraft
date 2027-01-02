package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** Shaft cycles and successful plastic deformation are different facts.
 * The retained WorkpieceRenderer alone draws the outside anvil contents. */
final class ForgeStroke {
    private ForgeStroke() {}

    record Beat(double phase,double lift,double contact,double rebound,Vec3 pixel) {}

    /** PixelFace.toBlock in the smith's world-facing frame, then inverse-turn
     * about the centre of the retained anvil. The hammer does not turn it twice. */
    @Nullable static Vec3 target(PhysicalRoute path,int slot,int smith,int turn) {
        if (slot<0 || slot>=256 || smith<0 || smith>3) return null;
        var facing=Direction.from2DDataValue(smith);
        for (int n=0;n<(turn&3);n++) facing=facing.getCounterClockWise();
        double x=(slot&15)-7.5,z=(slot>>>4)-7.5;
        var point=switch(facing) {
            case NORTH -> new Vec3(x,0,z);
            case SOUTH -> new Vec3(-x,0,-z);
            case EAST -> new Vec3(-z,0,x);
            case WEST -> new Vec3(z,0,-x);
            default -> throw new IllegalArgumentException("Vertical smith");
        };
        return path.at("work_face").add(point);
    }

    static Beat beat(ActivityState a,long now,float partial) {
        var p=a.route;
        var hit=a.latest(now,"forge_strike");
        long last=a.data.getLong("struck");
        int ticks=a.data.getInt("period");
        double phase=ticks>0 && last>=0 && last<=now && a.data.getFloat("arm")>0
                ?unit((now-last+(double)partial)/ticks):0;
        int smith=a.sample.contains("smith_facing",Tag.TAG_ANY_NUMERIC)?a.sample.getInt("smith_facing"):-1;
        boolean struck=hit!=null && hit.count()>0 && hit.start()==last && last>=0;
        Vec3 at=struck?target(p,hit.slot(),smith,a.turn):null;
        double t=struck?(now-last+partial)/min(6.,hit.period()):1;
        double contact=struck?1-during(t,.21,.44):0;
        double bounce=struck?.076*stroke(t,.21,.47,.51,.82):0;
        // The cam loads slowly. After it slips the arm drops with gravity;
        // there is no second impact at a changed period or a stopped shaft.
        double lift=phase<.78?during(phase,.16,.78):1-pow((phase-.78)/.22,2);
        return new Beat(phase,unit(lift),contact,bounce,at);
    }

    static Vec3 turn(Vec3 point,Vec3 pivot,double angle) {
        var p=point.subtract(pivot);
        return pivot.add(p.x,p.y*cos(angle)-p.z*sin(angle),p.y*sin(angle)+p.z*cos(angle));
    }

    static CarrierPose draw(@Nullable DriveScene s,ActivityState a,long now,float partial) {
        var path=a.route;
        var beat=beat(a,now,partial);
        double angle=path.limit("lift_deg")*max(beat.lift(),beat.rebound());
        if (s==null) return CarrierPose.turned(angle);
        var m=s.mesh;
        double theta=toRadians(angle);
        double arc=TAU*beat.phase();
        var pivot=path.at("pivot");
        var tail=turn(path.at("tappet"),pivot,theta);
        var axle=path.at("cam");
        var pin=axle.add(radial(Y,X,arc).scale(1.17));
        var feed=path.run("drive").path();
        m.rod(m.shaft,feed.get(0),feed.get(1),.84);
        m.rod(m.shaft,feed.get(1),axle,.84);
        s.wheel(m.frame,axle,Y,X,2.16,1.18,arc,0);
        var clevis=pin.add(0,0,.81);
        m.rod(m.edge,pin,clevis,.37);
        m.rod(m.shaft,clevis,tail,.27);
        m.rod(m.edge,tail.add(-2.22,0,0),tail.add(2.22,0,0),.43);
        m.rod(m.edge,pivot.add(-3.3,0,0),pivot.add(3.3,0,0),.84);
        var weight=turn(tailAtRest(path),pivot,theta);
        m.box(m.brace,weight,4.44,2.27,1.79);
        var heel=turn(path.at("die"),pivot,theta);
        // Only a confirmed blow deploys the floating die. A missed turn leaves
        // the baked shoe's gap clear and cannot change the visible piece.
        if (beat.pixel()!=null && beat.contact()>0 && visibleAnvil(s,path))
            shoe(s,heel,beat.pixel(),beat.contact(),path);
        heat(s,a,now,partial);
        return CarrierPose.turned(angle);
    }

    private static boolean visibleAnvil(DriveScene s,PhysicalRoute route) {
        var p=route.at("anvil");
        var pos=BlockPos.containing(p.x/16,p.y/16,p.z/16);
        var level=s.master.getLevel();
        var world=ActivityState.world(s.master,pos);
        if (level==null || !level.hasChunkAt(world)) return false;
        var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(world).getBlock());
        return id.getNamespace().equals("exile_tinkers") && id.getPath().equals("workpiece");
    }

    private static Vec3 tailAtRest(PhysicalRoute p) {
        return p.at("tappet").add(0,2.5,-2.1);
    }

    private static void shoe(DriveScene s,Vec3 heel,Vec3 pixel,double t,PhysicalRoute p) {
        var m=s.mesh;
        var end=heel.lerp(pixel,t);
        var slider=new Vec3(end.x,heel.y-.16,end.z);
        var left=heel.add(0,-.16,0);
        m.rod(m.frame,left,slider,.16);
        double bottom=max(pixel.y,heel.y-t*p.limit("shoe_gap"));
        double width=min(.96,p.limit("die_width"));
        m.box(m.shaft,new Vec3(end.x,(bottom+heel.y)*.5,end.z),width,heel.y-bottom,width);
        if (t>.98) m.box(m.edge,end.add(0,.081,0),.94,.16,.94);
    }

    static void heat(DriveScene s,ActivityState a,long now,float partial) {
        var m=s.mesh;
        var p=a.route;
        var hot=a.latest(now,"forge_heat");
        if (hot!=null && hot.item()!=null && hot.count()>0) {
            double t=hot.fraction(now,partial);
            var air=p.run("air");
            var pump=p.at("bellows");
            double extent=1.87*stroke(t,0,.35,.48,1);
            var cap=pump.add(0,3.1-extent,0);
            m.box(m.frame,cap,8,.59,6.45);
            for (int i=0;i<4;i++) {
                var layer=pump.add(0,-1,0).lerp(cap,(i+.5)/4);
                m.box(m.brace,layer,7.66-(i%2)*.75,(4-extent)*.21,6.1-(i%2)*.66);
            }
            var nozzle=air.at(.89);
            m.rod(m.shaft,pump,nozzle,.54);
            double volume=stroke(t,.04,.39,.72,1);
            if (volume>0) m.rod(BodyMesh.light(0xffffb958),nozzle,air.at(1),.47*volume);
            var fire=p.at("hearth");
            for (int j=-2;j<=2;j++)
                m.box(BodyMesh.light(0xfff29145),fire.add(j*1.4,volume*.61,0),1.29,.53+volume,2.13);
            // The smith retains the ingot. Only its contact edge enters the mouth.
            if (t<.93) s.item(hot.item(),fire.add(0,1.84,3.32-2.72*stroke(t,0,.27,.62,.93)),3.2f,true);
        }
        var wash=a.latest(now,"forge_quench");
        if (wash!=null && wash.item()!=null && wash.count()>0 && wash.to()!=null) {
            var at=PhysicalRoute.cell(wash.to());
            if (at.distanceToSqr(p.at("quench"))>16*16) return;
            double t=wash.fraction(now,partial);
            var water=p.at("quench");
            var deep=stroke(t,0,.33,.72,1);
            s.item(wash.item(),water.add(0,3.2-3.63*deep,0),3.5f,true);
            if (!s.quiet && deep>.6)
                s.ring(BodyMesh.light(0x889fdae4),water.add(0,.19+2*stageSteam(t),0),X,Z,1.7+t*2,.29,.25);
        }
    }

    private static double stageSteam(double t) { return during(t,.24,.88); }
}
