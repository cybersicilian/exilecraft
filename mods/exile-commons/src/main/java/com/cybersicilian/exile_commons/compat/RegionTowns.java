package com.cybersicilian.exile_commons.compat;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;

/**
 * Hands Exile Wilderness a reader of towns for the atlas's region entries (#1452), over IMC ("region_towns") so
 * neither mod needs the other to build. For an asking player and a test on a town's centre (is it in this region?),
 * it returns one row per town in the player's dimension, in JDK types only: name, tier (String); population, x, z
 * (Integer); wealth (the treasury in coins, String); food_days, mood, standing (Double); acquainted (Boolean: the
 * player keeps an account there or its folk know them). Wilderness's {@code RegionTowns} reads these keys.
 *
 * The figures are the town's own ledger as of its last daily step: realms sum these, and keep no stats of their own
 * (docs/realms.md R1).
 *
 * <p>A second reader ("towns"), {@code Function<MinecraftServer, List<Map<String, Object>>>}, lists every founded town
 * in every dimension with no player asking, for the world map: name, tier, dimension (String); population, x, z
 * (Integer).
 */
public final class RegionTowns {
    private RegionTowns() {
    }

    public static void enqueue(InterModEnqueueEvent event) {
        if (ModList.get().isLoaded("exile_wilderness")) {
            InterModComms.sendTo("exile_wilderness", "region_towns",
                    () -> (BiFunction<ServerPlayer, Predicate<BlockPos>, List<Map<String, Object>>>) RegionTowns::rows);
            InterModComms.sendTo("exile_wilderness", "towns",
                    () -> (Function<MinecraftServer, List<Map<String, Object>>>) RegionTowns::all);
        }
    }

    static List<Map<String, Object>> all(MinecraftServer server) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            Settlement s = t.settlement;
            out.add(Map.of("name", s.name, "tier", s.tier.name().toLowerCase(Locale.ROOT), "dimension", t.dimension,
                    "population", s.population(), "x", t.center.getX(), "z", t.center.getZ()));
        }
        return out;
    }

    static List<Map<String, Object>> rows(ServerPlayer player, Predicate<BlockPos> inRegion) {
        String dim = player.level().dimension().location().toString();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SettlementData.Town t : SettlementData.get(player.server).towns()) {
            if (!t.dimension.equals(dim) || !inRegion.test(t.center)) {
                continue;
            }
            Settlement s = t.settlement;
            double standing = s.standing(Characters.id(player));
            out.add(Map.ofEntries(
                    Map.entry("name", s.name),
                    Map.entry("tier", s.tier.name().toLowerCase(Locale.ROOT)),
                    Map.entry("population", s.population()),
                    Map.entry("wealth", Coins.format(s.market.treasury())),
                    Map.entry("food_days", foodDays(s)),
                    Map.entry("mood", s.averageMood()),
                    Map.entry("standing", standing),
                    Map.entry("acquainted", t.accounts.containsKey(Characters.id(player)) || standing != 0),
                    Map.entry("x", t.center.getX()),
                    Map.entry("z", t.center.getZ())));
        }
        return out;
    }

    /** Days the town's food stock lasts, one ration a person a day (the measure its growth rule uses). */
    private static double foodDays(Settlement s) {
        double stock = 0;
        for (Commodity c : DailyTick.goods.all()) {
            if (c.food()) {
                stock += s.market.stock(c.id());
            }
        }
        return s.population() == 0 ? Double.POSITIVE_INFINITY : stock / s.population();
    }
}
