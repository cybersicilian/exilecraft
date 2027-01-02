package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Machine-specific paths use the same controller-relative pixels as signature parts.
 * Expanding a structure selects that drawing's coordinates, never a global machine size. */
final class ProcessRoutes {
    enum Action { SAW, TURN, DRESS, CRUSH, SIFT, PRESS, PULP, WASH, HEAT, CHILL, CONDENSE, DISCHARGE, FOCUS,
        SPIN, WEAVE, HAMMER, ASSEMBLE, MIX, SEPARATE, ROLL, TEND, RECLAIM, MINE, DIGEST, CURE, SMELT, FIRE, GRIND }
    record Point(double x,double y,double z) {
        Vec3 at() { return new Vec3(x/16,y/16,z/16); }
        boolean valid() { return Math.abs(x)<=1024 && Math.abs(y)<=1024 && Math.abs(z)<=1024; }
    }
    /** A dummy pile is a prop, displaced by the real stock. Match the authored
     * region and material together to leave the rack, rails and carriage intact. */
    record Prop(String material,Point lo,Point hi) {
        boolean includes(BlockFaceGrid.Vertex p) {
            return p.x()*16>=lo.x && p.x()*16<=hi.x && p.y()*16>=lo.y && p.y()*16<=hi.y
                    && p.z()*16>=lo.z && p.z()*16<=hi.z;
        }
    }
    record Route(String stock, String table, Action action, Point feed, Point tool, Point release,
                 Point bin, float size, @Nullable String standIn, @Nullable Prop prop, @Nullable Point fluidBin, @Nullable Point fluidFeed) {
        boolean valid() {
            return stock!=null && table!=null && action!=null && feed!=null && tool!=null && release!=null && bin!=null
                    && size>0 && size<=3 && feed.valid() && tool.valid() && release.valid() && bin.valid()
                    && (fluidBin==null || fluidBin.valid()) && (fluidFeed==null || fluidFeed.valid())
                    && (prop==null || prop.lo!=null && prop.hi!=null && prop.material!=null);
        }
        boolean hand() { return stock.equals("stroke_stock"); }
        boolean timed() { return action==Action.SAW || action==Action.TURN || action==Action.DRESS; }
    }
    private static Map<String,Route> routes;
    static void reset() { routes=null; }
    @Nullable static Route get(String model) {
        if (routes==null) routes=read();
        return routes.get(model);
    }
    private static Map<String,Route> read() {
        var file=ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"process_paths.json");
        try (var reader=Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            var paths=new Gson().fromJson(reader,new TypeToken<Map<String,Route>>() {});
            if (paths==null) return Map.of();
            paths.entrySet().removeIf(e->e.getValue()==null || !e.getValue().valid());
            return Map.copyOf(paths);
        } catch (IOException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Cannot load {}. Keeping the original machine dressings.",file,ex);
            return Map.of();
        }
    }
    private ProcessRoutes() {}
}
