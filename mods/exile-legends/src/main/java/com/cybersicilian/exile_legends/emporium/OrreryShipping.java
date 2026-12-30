package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.Caravans;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Project a short stretch of a known crossing. No cargo, endpoint identifiers or route table leave the server. */
final class OrreryShipping {
    private OrreryShipping() {}
    static final int LIMIT=12;
    private record Direction(UUID from,UUID to) {}
    private record Sailing(Direction direction,long left,long arrives) {}

    static ListTag sample(Geo.Frame frame,Set<UUID> ports,Collection<Transport.Link> links,
                          Caravans.Traffic traffic,long dayTime,long gameTime) {
        var ships=new ListTag();
        if (!traffic.linked() || traffic.loads().isEmpty() || ports.size()<2) return ships;
        var lanes=new HashMap<Direction,Transport.Link>();
        for (var lane:links) {
            if (!lane.sea || !lane.surveyed || lane.route==null || lane.route.length()<=0
                    || !ports.contains(lane.a) || !ports.contains(lane.b)) continue;
            lanes.put(new Direction(lane.a,lane.b),lane);
            lanes.put(new Direction(lane.b,lane.a),lane);
        }
        if (lanes.isEmpty()) return ships;
        var seen=new HashSet<Sailing>();
        for (var load:traffic.loads()) {
            var direction=new Direction(load.from(),load.to());
            var lane=lanes.get(direction);
            if (lane==null || !load.onTheRoad(dayTime) || !Double.isFinite(load.cargo()) || load.cargo()<=0
                    || !seen.add(new Sailing(direction,load.leftAt(),load.arrives()))) continue;
            // Commerce measures journeys in day time. The renderer uses the steady game clock.
            int span=(int)Math.min(WorldOrrery.REFRESH,load.arrives()-dayTime);
            boolean outbound=lane.a.equals(load.from());
            double start=load.progress(dayTime),end=load.progress(dayTime+span);
            double[] a=lane.route.at(outbound?start:1-start);
            double[] b=lane.route.at(outbound?end:1-end);
            var ship=WorldOrrery.pin(frame,a[0],a[1]);
            var target=Geo.at(frame,b[0],64,b[1]);
            ship.putDouble("east",Math.IEEEremainder(target.longitude()-ship.getDouble("longitude"),360));
            ship.putDouble("north",target.latitude()-ship.getDouble("latitude"));
            ship.putLong("at",gameTime);
            ship.putInt("span",span);
            ships.add(ship);
            if (ships.size()==LIMIT) break;
        }
        return ships;
    }

    static double fraction(CompoundTag ship,double time) {
        double age=time-ship.getLong("at");
        int span=ship.getInt("span");
        return span>0 && age>=0 && age<span ? age/span : -1;
    }
}
