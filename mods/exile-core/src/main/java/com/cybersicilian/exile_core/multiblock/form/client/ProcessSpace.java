package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.client.ProcessRoutes.Route;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The renderer turns clockwise about the controller's centre. The sleeves
 * are in world axes. Authored rails, lifts and the bed are in drawing axes. */
final class ProcessSpace {
    private ProcessSpace() {}

    static Vec3 world(FormedMasterBlockEntity m,Vec3 at) {
        for (int i=0;i<(m.rotation()&3);i++) at=new Vec3(1-at.z,at.y,at.x);
        return at.add(Vec3.atLowerCornerOf(m.getBlockPos()));
    }

    static Vec3 drawing(FormedMasterBlockEntity m,Vec3 offset) {
        for (int i=0;i<(m.rotation()&3);i++) offset=new Vec3(offset.z,offset.y,1-offset.x);
        return offset;
    }

    static AABB bounds(FormedMasterBlockEntity m,Route route,ProcessDisplay.View view) {
        var routeBox=new AABB(world(m,route.feed().at()),world(m,route.bin().at()));
        routeBox=include(routeBox,world(m,route.release().at()));
        routeBox=include(routeBox,world(m,route.tool().at()));
        if (route.fluidFeed()!=null) routeBox=include(routeBox,world(m,route.fluidFeed().at()));
        if (route.fluidBin()!=null) routeBox=include(routeBox,world(m,route.fluidBin().at()));
        for (var leg:view.job().legs()) {
            var p=world(m,Vec3.atCenterOf(leg.offset()));
            routeBox=include(routeBox,p.add(0,.44,0));
            routeBox=include(routeBox,p);
        }
        for (var p:view.inlets()) routeBox=include(routeBox,Vec3.atCenterOf(m.getBlockPos().offset(p.offset())).relative(p.side(),.64));
        for (var p:view.outlets()) routeBox=include(routeBox,Vec3.atCenterOf(m.getBlockPos().offset(p.offset())).relative(p.side(),.64));
        // Piece width, mixed-material rows, raised carriage and stacked boards.
        return routeBox.inflate(Math.max(1,2*route.size())).expandTowards(0,route.size(),0);
    }

    private static AABB include(AABB box,Vec3 point) {
        return box.minmax(new AABB(point,point));
    }
}
