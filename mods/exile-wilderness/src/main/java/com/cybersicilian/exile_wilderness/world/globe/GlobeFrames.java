package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.cybersicilian.exile_wilderness.world.border.DimensionBorders;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The globe's coordinate frames (docs/globe.md § Coordinates), handed to Exile Core, which shows every place on the
 * globe as latitude, longitude and altitude. The overworld's frame is the sphere's map out to the south pole; every
 * dimension that maps the same sphere at a scale (rings/dimensions.json: the Undergarden, the Nether, the Core, the
 * Welkin, the Aether, the 1:1 worlds) gets that frame scaled, with its own sea level as the altitude datum, or the
 * overworld's where it has the overworld's heights. Without the Boundary Seas there is no sphere and no frame, and
 * places keep showing x, y and z.
 */
public final class GlobeFrames {
    private GlobeFrames() {
    }

    /** After DimensionBorders has read the rules (both at LOW priority, this registered after it). */
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        GeoFrames.publish(server, frames(server, RingInstaller.sea()));
    }

    static Map<ResourceLocation, Geo.Frame> frames(MinecraftServer server, BoundarySea sea) {
        Map<ResourceLocation, Geo.Frame> out = new HashMap<>();
        if (!sea.on()) {
            return out;
        }
        int seaLevel = server.overworld().getSeaLevel();
        Geo.Frame crust = new Geo.Frame(sea.pole(), seaLevel);
        for (ServerLevel level : server.getAllLevels()) {
            ResourceLocation id = level.dimension().location();
            if (level.dimension() == Level.OVERWORLD) {
                out.put(id, crust);
                continue;
            }
            DimensionBorders.onGlobe(id).ifPresent(on ->
                    out.put(id, crust.scaled(on.scale(), on.overworldHeights() ? seaLevel : level.getSeaLevel())));
        }
        return out;
    }
}
