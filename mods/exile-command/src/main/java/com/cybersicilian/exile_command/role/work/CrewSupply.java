package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.command.MaterialBill;
import com.cybersicilian.exile.rules.work.job.WorkRota.Demand;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.growth.TownGrowth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The same short-lived count drives the work queue and the Charter readout. */
public record CrewSupply(long tick, Demand timber, Demand stone, Map<ResourceLocation, Long> stock,
                         Set<String> species, boolean fibre, boolean renew, java.util.List<Lack> shortfalls, CampNeeds camp) {
    public record Lack(String item, int count, boolean timber) {}

    public static final int STORES = 8;
    private static final Map<ServerLevel, Map<UUID, CrewSupply>> CACHE = new WeakHashMap<>();

    static void changed(ServerLevel level, UUID town) {
        var towns = CACHE.get(level);
        if (towns != null) towns.remove(town);
    }

    public static CrewSupply read(ServerLevel level, Home home) {
        long now = level.getGameTime();
        var cache = CACHE.computeIfAbsent(level, l -> new HashMap<>());
        var last = cache.get(home.town());
        if (last != null && now >= last.tick && now - last.tick < 40) return last;
        var stock = CoreStores.publicStock(level, home.hall(), TownGrowth.STORES);
        Map<Item, Integer> wanted = TownGrowth.wanted(level, home.town(), home.hall());
        var camp = CampNeeds.read(level, home, stock, wanted);
        long wood = 0, rock = 0;
        Set<String> requested = new HashSet<>();
        boolean roomForLogs = false;
        Set<ResourceLocation> joinery = new HashSet<>();
        for (var need : wanted.entrySet()) {
            if (need.getKey().builtInRegistryHolder().is(ItemTags.LOGS)) {
                wood += need.getValue();
                if (room(level, home, need.getKey())) {
                    roomForLogs = true;
                    requested.add(BuiltInRegistries.ITEM.getKey(need.getKey()).toString());
                }
            }
            else if (need.getKey() == Items.COBBLESTONE) rock += need.getValue();
            else if (need.getKey() == Items.COBBLESTONE_STAIRS)
                rock += MaterialBill.stone(-stock.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE), 0L),
                        need.getValue());
            else if (need.getKey().builtInRegistryHolder().is(ItemTags.PLANKS)
                    || need.getKey().builtInRegistryHolder().is(ItemTags.WOODEN_STAIRS)) {
                var id = BuiltInRegistries.ITEM.getKey(need.getKey());
                if (id.getPath().endsWith("_planks") || id.getPath().endsWith("_stairs"))
                    joinery.add(id.withPath(p -> p.substring(0, p.length() - 7)));
            }
        }
        for (var woodId : joinery) {
            var log = woodId.withSuffix("_log");
            var item = BuiltInRegistries.ITEM.get(log);
            if (item == Items.AIR || !item.builtInRegistryHolder().is(ItemTags.LOGS)) continue;
            var plank = woodId.withSuffix("_planks");
            var steps = woodId.withSuffix("_stairs");
            long boards = wanted.getOrDefault(BuiltInRegistries.ITEM.get(plank), 0);
            long required = MaterialBill.logs(-stock.getOrDefault(log, 0L),
                    boards == 0 ? -stock.getOrDefault(plank, 0L) : boards, wanted.getOrDefault(BuiltInRegistries.ITEM.get(steps), 0));
            if (required > 0 && room(level, home, item)) {
                wood += required;
                roomForLogs = true;
                requested.add(log.toString());
            }
        }
        var shortfalls = wanted.entrySet().stream()
                .filter(e -> e.getValue() > 0 && e.getKey() != Items.COBBLESTONE)
                .map(e -> new Lack(BuiltInRegistries.ITEM.getKey(e.getKey()).toString(), e.getValue(),
                        e.getKey().builtInRegistryHolder().is(ItemTags.LOGS)))
                .sorted(java.util.Comparator.comparingInt(Lack::count).reversed().thenComparing(Lack::item))
                .toList();
        var result = new CrewSupply(now,
                new Demand(Hand.count(stock, "#minecraft:logs"), wood, wood > 0 ? roomForLogs : room(level, home, Items.OAK_LOG)),
                new Demand(stock.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE), 0L), rock,
                        room(level, home, Items.COBBLESTONE)), Map.copyOf(stock), Set.copyOf(requested), FibreCut.needed(wanted, stock),
                CommonsDistricts.all(level, home.hall(), DistrictKind.WOODLOT).stream()
                        .anyMatch(d -> !d.paused() && !d.plantings().isEmpty()), shortfalls, camp);
        cache.put(home.town(), result);
        return result;
    }

    /** Opening a binding task must not inflate the timber bill or license more felling. */
    Demand woodlot() {
        return (renew || fibre || camp.gather()) && !timber.gather() ? new Demand(0, 0, true) : timber;
    }

    /** Once the stone order is met, only already exposed coal may keep the miners at work. */
    boolean fuel() {
        long torches = shortfalls.stream().filter(l -> l.item().equals("minecraft:torch")).mapToLong(Lack::count).sum();
        return torches > 0 && Hand.count(stock, "#minecraft:coals") < Math.ceilDiv(torches, 4L);
    }

    Demand quarry() {
        return !stone.gather() && (fuel() || camp.gather()) ? new Demand(0, 0, true) : stone;
    }

    private static boolean room(ServerLevel level, Home home, Item item) {
        return CrewDepot.route(level, home, new ItemStack(item)).isPresent();
    }
}
