package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile.rules.infinity.SupplyPlan;
import com.cybersicilian.exile.rules.infinity.SupplyPlan.Service;
import com.cybersicilian.exile.rules.infinity.SupplyPlan.Wing;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** A live service follows a physical Fulgurium Wire run from an engine contact to a working boss frame.
 * Cache positions only. Recheck every cell and both ends before applying a field, including inside a paid pulse. */
final class SupplyNetwork {
    static final String POWER = "servicePower";
    private static final ResourceLocation WIRE = ResourceLocation.parse("exile_frontier:fulgurium_wire");
    private static final int MAX_WIRES = 512;
    private static final Map<FormedMachine, Routes> NETWORKS = new WeakHashMap<>();
    private record Path(BlockPos outlet, List<BlockPos> wire) {}
    private record Routes(long found, Map<Service, Path> paths) {}

    private SupplyNetwork() {}

    static void invalidate(FormedMachine engine) { NETWORKS.remove(engine); }

    private static boolean wire(ServerLevel level, BlockPos pos) {
        var block = BuiltInRegistries.BLOCK.get(WIRE);
        return block != Blocks.AIR && level.hasChunkAt(pos) && level.getBlockState(pos).is(block);
    }

    private static FormedMasterBlockEntity supplier(ServerLevel level, BlockPos outlet) {
        if (!level.hasChunkAt(outlet)) return null;
        var master = FormedParts.loadedMaster(level, outlet).orElse(null);
        if (master == null || !level.shouldTickBlocksAt(master.controllerPos()) || !InfinityField.poweredAt(master))
            return null;
        for (var cell : master.layout().cellsOf("service"))
            if (master.worldPos(cell).equals(outlet)) return master;
        return null;
    }

    private static Routes trace(FormedMachine engine, ServerLevel level) {
        var routes = new EnumMap<Service, Path>(Service.class);
        var queued = new ArrayDeque<BlockPos>();
        var parent = new HashMap<BlockPos, BlockPos>();
        for (var cell : engine.layout().cellsOf("service")) {
            var contact = engine.worldPos(cell);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var next = contact.relative(side);
                if (wire(level, next) && !parent.containsKey(next)) {
                    queued.add(next);
                    parent.put(next, null);
                }
            }
        }
        while (!queued.isEmpty()) {
            var current = queued.remove();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var next = current.relative(side);
                if (parent.containsKey(next) || !level.hasChunkAt(next)) continue;
                if (wire(level, next)) {
                    if (parent.size() >= MAX_WIRES) continue;
                    queued.add(next);
                    parent.put(next, current);
                    continue;
                }
                var source = supplier(level, next);
                if (source == null) continue;
                for (Service s : Service.values()) {
                    if (!source.definition().equals(InfinityField.id(s.machine)) || routes.containsKey(s)) continue;
                    var path = new ArrayList<BlockPos>();
                    for (var p = current; p != null; p = parent.get(p)) path.add(p);
                    routes.put(s, new Path(next, List.copyOf(path)));
                }
            }
        }
        return new Routes(level.getGameTime(), routes);
    }

    private static FormedMasterBlockEntity lookup(ServerLevel level, Path path, Service service) {
        if (path == null) return null;
        for (var pos : path.wire()) if (!wire(level, pos)) return null;
        var source = supplier(level, path.outlet());
        if (source == null || !source.definition().equals(InfinityField.id(service.machine))) return null;
        if (service == Service.SEAM && !WorldSeam.connected(source)) return null;
        return source;
    }

    static boolean connected(FormedMachine engine, Set<Service> services) {
        if (!(engine.level() instanceof ServerLevel level)) return false;
        var routes = NETWORKS.get(engine);
        if (routes == null) return false;
        for (var service : services)
            if (lookup(level, routes.paths().get(service), service) == null) return false;
        return true;
    }

    /** First check every source, then charge the complete set on the server thread. No partial debit. */
    static boolean serve(FormedMachine engine, Set<Wing> wings, boolean pay) {
        if (!(engine.level() instanceof ServerLevel level)) return false;
        var routes = NETWORKS.get(engine);
        if (routes == null || level.getGameTime() - routes.found() >= 20) {
            routes = trace(engine, level);
            NETWORKS.put(engine, routes);
        }
        var payments = new EnumMap<Service, FormedMasterBlockEntity>(Service.class);
        for (var service : SupplyPlan.required(wings)) {
            var source = lookup(level, routes.paths().get(service), service);
            if (source == null || pay && (Charge.stored(source, POWER) < SupplyPlan.cost(service, wings)
                    || !new ServiceMedia(source, service).canSupply(SupplyPlan.flow(service, wings)))
                    || service == Service.RECORD && wings.contains(Wing.RESTORATION)
                    && !source.data().contains("Structure")) {
                if (!engine.data().getString("serviceFault").equals(service.machine)) {
                    engine.data().putString("serviceFault", service.machine);
                    engine.changed();
                }
                return false;
            }
            payments.put(service, source);
        }
        if (pay) payments.forEach((service, source) -> {
            Charge.spend(source, POWER, SupplyPlan.cost(service, wings));
            new ServiceMedia(source, service).consume(SupplyPlan.flow(service, wings));
        });
        if (engine.data().contains("serviceFault")) {
            engine.data().remove("serviceFault");
            engine.changed();
        }
        return true;
    }

    static Set<Wing> enabled(FormedMachine engine) {
        var result = EnumSet.noneOf(Wing.class);
        for (var wing : Wing.values())
            if (WorldEngine.fitted(engine, wing.name().toLowerCase(java.util.Locale.ROOT))) result.add(wing);
        return result;
    }
}
