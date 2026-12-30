package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.growth.TownFixtures;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** A destination is a real stop. The nearest tool box need not be where the town stacks its stone. */
final class CrewDepot {
    private CrewDepot() {}

    record Stop(BlockPos at, int radius, boolean yard) {
        boolean ready(ServerLevel level) {
            return level.hasChunkAt(at) && (!yard || CoreStores.publicPile(level, at));
        }

        ItemStack put(ServerLevel level, ItemStack goods, boolean preview) {
            if (!ready(level)) return goods;
            return CoreStores.deposit(level, at, radius, goods, preview);
        }

        double reach() { return yard ? 3.5 : 2.5; }
    }

    static Stop hall(Home home) { return new Stop(home.hall(), CrewSupply.STORES, false); }

    static List<Stop> yards(ServerLevel level, Home home) {
        var result = new ArrayList<Stop>();
        for (var center : TownFixtures.yardCenters(level, home.town())) {
            var stop = new Stop(center, TownFixtures.YARD_SIDE / 2, true);
            if (stop.ready(level)) result.add(stop);
        }
        if (result.size() > 1) CommonsDistricts.largest(level, home.hall(), DistrictKind.STOCKPILE).ifPresent(d ->
                result.sort(java.util.Comparator.comparing(s -> !d.cells.contains(s.at.getX(), s.at.getZ()))));
        return result;
    }

    /** Ordinary equipment can be lent by a town yard even when there are no barrels at the hall. */
    static Optional<BlockPos> tool(ServerLevel level, Home home, java.util.function.Predicate<ItemStack> wants) {
        var near = CoreStores.source(level, home.hall(), CrewSupply.STORES, wants);
        if (near.isPresent()) return near;
        for (var yard : yards(level, home)) {
            var from = CoreStores.source(level, yard.at(), yard.radius(), wants);
            if (from.isPresent() && CoreStores.publicPile(level, from.get())) return from;
        }
        return Optional.empty();
    }

    /** Try all the public yards. A nearby fixed store is the fallback. */
    static Optional<Stop> route(ServerLevel level, Home home, ItemStack stack) {
        return route(level, home, stack, stop -> true);
    }

    /** A hauler can try another known store without changing the town's preferred yard. */
    static Optional<Stop> route(ServerLevel level, Home home, ItemStack stack, java.util.function.Predicate<Stop> reachable) {
        if (stack.isEmpty()) return Optional.empty();
        var one = stack.copyWithCount(1);
        var near = hall(home);
        boolean bulk = CoreStores.bulk(stack);
        if (!bulk && reachable.test(near) && near.put(level, one, true).isEmpty()) return Optional.of(near);
        for (var yard : yards(level, home)) {
            if (reachable.test(yard) && yard.put(level, one, true).isEmpty()) return Optional.of(yard);
        }
        return bulk && reachable.test(near) && near.put(level, one, true).isEmpty() ? Optional.of(near) : Optional.empty();
    }
}
