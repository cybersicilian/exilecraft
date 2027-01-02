package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.ui.client.machine.ColumnDeck.Transfer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.Vec3;

/** A single draw of an already committed game transfer, including empty return.
 * A manual lid visit has no trolley. The bridge follows the actual rack cell. */
record CraneReach(Vec3 at,Vec3 girder,double jaws,double first,double second,boolean carrying) {
    static boolean installed(FormedMasterBlockEntity m,BlockPos local,String name) {
        var level=m.getLevel();
        var p=ActivityState.world(m,local);
        if (level==null || !level.hasChunkAt(p)) return false;
        var id=BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock());
        return id.getNamespace().equals("hbm") && id.getPath().equals(name);
    }

    static boolean valid(FormedMasterBlockEntity m,Transfer move) {
        return (move.source()==null || installed(m,move.source().pos().above(),"rbmk_lid"))
                && (move.target()==null || installed(m,move.target().pos().above(),"rbmk_lid"))
                && (move.manual() || installed(m,move.rack().pos(),"rbmk_crane"));
    }

    private static Vec3 above(Vec3 p,double y) { return new Vec3(p.x,y,p.z); }

    static CraneReach sample(Transfer move,double progress,double travel,double rail) {
        Vec3 start=move.start(),end=move.end();
        double t=unit(progress);
        if (move.manual()) {
            double open=stroke(t,0,.19,.81,1);
            return new CraneReach(start.lerp(end,during(t,.16,.84)),Vec3.ZERO,0,
                    move.source()==null?0:open,move.target()==null?0:open,t>=.13 && t<.87);
        }
        Vec3 home=above(move.rack().top(),travel);
        Vec3 a=above(start,travel),b=above(end,travel);
        // Independent rail, cross-slide and cable phases. Lift starts with
        // captured jaws, the downstroke ends before the jaws can retract.
        Vec3 at;
        if (t<.12) at=home.lerp(a,during(t,0,.12));
        else if (t<.25) at=a.lerp(start,during(t,.12,.25));
        else if (t<.42) at=start.lerp(a,during(t,.29,.42));
        else if (t<.66) at=a.lerp(b,during(t,.42,.66));
        else if (t<.78) at=b.lerp(end,during(t,.66,.78));
        else if (t<.92) at=end.lerp(b,during(t,.82,.92));
        else at=b.lerp(home,during(t,.92,1));
        double grip=stroke(t,.245,.29,.78,.82);
        return new CraneReach(at,above(at,rail),grip,stroke(t,.12,.22,.31,.42),
                stroke(t,.57,.70,.835,.92),t>=.29 && t<.78);
    }

    /**
     * Guard the actual path with loaded cells only. Clearance is computed at
     * visibility time. A solid cover may hide the bridge, never authorize work.
     * Unknown or deeply enclosed spans keep just the endpoint indications.
     */
    record Height(double travel,double rail) {}

    /** The two long tracks do not follow the cross-slide. Keep a single
     * footprint for both moving and parked gear, including outboard racks. */
    record Span(double west,double east,double near,double far) {
        static Span of(PhysicalRoute path,ColumnDeck.Rack rack) {
            var p=rack.top();
            return new Span(min(path.run("west_rail").at(0).x,p.x-9),
                    max(path.run("east_rail").at(0).x,p.x+9),
                    min(path.at("column_origin").z,p.z-4),max(path.at("column_last").z,p.z+4));
        }
    }

    @Nullable static Height height(FormedMasterBlockEntity m,ColumnDeck deck,ColumnDeck.Rack rack,
                                   @Nullable Transfer move,int bay) {
        var path=deck.route;
        var home=rack.top();
        var span=Span.of(path,rack);
        double gap=path.limit("rail_y")-path.limit("travel_y");
        // Home and all three horizontal legs share an elevation. A high
        // obstruction in the last leg must not invalidate an earlier leg.
        double h=deck.firstTravel+bay*24;
        var start=move==null?home:move.start();
        var end=move==null?home:move.end();
        int levels=deck.ordered.size()==1?4:1;
        for (int i=0;i<levels;i++,h+=16) {
            double y=h+gap;
            if (!tower(m,home,h+gap-3) || !tower(m,start,h) || !tower(m,end,h)) return null;
            if (!air(m,span.west-2,span.west+2,y-3,y+1.2,span.near-4,span.far+4)
                    || !air(m,span.east-2,span.east+2,y-3,y+1.2,span.near-4,span.far+4)) continue;
            // At most one rectangle of potentially occupied rail for this
            // visit. A parked crane needs just its own transverse bar.
            double z0=min(home.z,min(start.z,end.z)),z1=max(home.z,max(start.z,end.z));
            if (!air(m,span.west,span.east,y-4.2,y+2.28,z0-4.4,z1+4.4)) continue;
            if (swept(m,home,start,h,y) && swept(m,start,end,h,y) && swept(m,end,home,h,y))
                return new Height(h,y);
        }
        return null;
    }

    private static boolean tower(FormedMasterBlockEntity m,Vec3 p,double h) {
        return air(m,p.x,p.x,p.y+.01,h,p.z,p.z);
    }

    private static boolean swept(FormedMasterBlockEntity m,Vec3 a,Vec3 b,double h,double y) {
        int parts=(int)ceil(max(abs(b.x-a.x),abs(b.z-a.z))/12);
        if (parts>64) return false;
        for (int i=0;i<parts;i++) {
            var p=a.lerp(b,i/(double)parts);
            var q=a.lerp(b,(i+1.)/parts);
            if (!air(m,min(p.x,q.x)-4,max(p.x,q.x)+4,h-4,y,min(p.z,q.z)-3,max(p.z,q.z)+3)) return false;
        }
        return true;
    }

    /** Never request an unloaded chunk. Space is tested before converting the
     * local controller-space pixels to world blocks, including negative cells. */
    private static boolean air(FormedMasterBlockEntity m,double x0,double x1,double y0,double y1,double z0,double z1) {
        var level=m.getLevel();
        if (level==null) return false;
        for (int z=(int)floor(z0/16);z<=floor(z1/16);z++)
            for (int x=(int)floor(x0/16);x<=floor(x1/16);x++)
                for (int y=(int)floor(y0/16);y<=floor(y1/16);y++) {
                    var p=ActivityState.world(m,new BlockPos(x,y,z));
                    if (level.isOutsideBuildHeight(p) || !level.hasChunkAt(p) || !level.isEmptyBlock(p)) return false;
                }
        return true;
    }
}
