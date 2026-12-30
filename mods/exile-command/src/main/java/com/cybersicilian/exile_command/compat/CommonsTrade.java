package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.Caravans;
import com.cybersicilian.exile_commons.world.StockOrders;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_commons.world.TownShop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Commons side of the post's trade orders (#1926), through Commons' read API: the town's links
 * ({@link TownLinks#linksOf}), the last day's flows ({@link TownLinks#flowsOf}) and its keep levels
 * ({@link Settlement#keeps}, {@link Settlement#setKeep}). A keep level changes the next day's {@link TownTrade} haul.
 * Loaded only with Commons.
 */
public final class CommonsTrade {
    private CommonsTrade() {}

    /** The book of the town round {@code post}, or empty when it stands in none. */
    public static Optional<TradeNetwork.Book> book(ServerPlayer player, BlockPos post) {
        ServerLevel level = player.serverLevel();
        SettlementData data = SettlementData.get(level.getServer());
        return data.townAt(level, post).map(t -> {
            var s = t.settlement;
            var links = TownLinks.linksOf(data, s.id);
            int tolled = 0, closed = 0;
            for (var link : links) {
                if (!link.inRange()) continue;
                var other = data.town(link.a.equals(s.id) ? link.b : link.a);
                if (other.isEmpty()) continue;
                var terms = TownTrade.law().terms(TownTrade.stall(other.get().settlement), TownTrade.stall(s));
                if (!terms.open()) closed++;
                else if (terms.tollPermille() > 0 || terms.tollPerUnit() > 0) tolled++;
            }
            return new TradeNetwork.Book(links.size(), tolled, closed, Settlement.SIMULATED.test(s),
                    StockOrders.maySignLocally(player, t), rows(s, t.member(player) && Settlement.SIMULATED.test(s)
                            ? Caravans.traffic(player.server.overworld().getDayTime()).inboundTenths(s.id) : Map.of()));
        });
    }

    /**
     * Same order as Goods, including empty workshop inputs. A rich town must not bury its shortages. At most
     * {@link TradeNetwork#MAX_ROWS}.
     */
    static List<TradeNetwork.Row> rows(Settlement s, Map<String, Integer> incoming) {
        Map<String, int[]> day = new HashMap<>(); // good -> {sent, got}
        for (TownTrade.Shipment sh : TownLinks.flowsOf(s.id)) {
            int[] f = day.computeIfAbsent(sh.commodity(), k -> new int[2]);
            if (sh.from().equals(s.id)) f[0] += sh.units();
            else f[1] += (int) Math.round(sh.received());
        }
        List<TradeNetwork.Row> out = new ArrayList<>();
        Map<String, ChainReadout.Row> plan = new java.util.LinkedHashMap<>();
        for (var r : ChainReadout.of(s, DailyTick.goods, DailyTick.professions)) plan.put(r.good(), r);
        // Keep yesterday's receipts even for goods below the market's current tier.
        day.keySet().stream().sorted().forEach(id -> plan.putIfAbsent(id, null));
        incoming.keySet().stream().sorted().forEach(id -> plan.putIfAbsent(id, null));
        for (var entry : plan.entrySet()) {
            Commodity c = DailyTick.goods.get(entry.getKey()).orElse(null);
            if (c == null) continue;
            var row = entry.getValue();
            int stock = (int) Math.floor(s.market.stock(c.id())), target = (int) Math.ceil(s.target(c)), keep = s.keep(c);
            int[] f = day.getOrDefault(c.id(), new int[2]);
            String icon = TownShop.goods(c.id()).map(i -> BuiltInRegistries.ITEM.getKey(i).toString()).orElse("");
            out.add(new TradeNetwork.Row(c.id(), icon, stock, target, keep, f[0], f[1],
                    row == null ? 0 : row.reserve(), row == null ? 0 : row.supply(), incoming.getOrDefault(c.id(), 0)));
        }
        return out.size() > TradeNetwork.MAX_ROWS ? List.copyOf(out.subList(0, TradeNetwork.MAX_ROWS)) : out;
    }

    /** Local orders keep the same permissions and compare-and-set semantics as a house reserve. */
    public static boolean setKeep(ServerPlayer player, BlockPos post, String good, int keep, int expected) {
        var town = SettlementData.get(player.server).townAt(player.serverLevel(), post);
        return town.isPresent() && StockOrders.set(player, town.get(), new ExportPlan.Revision(good, expected, keep), true);
    }
}
