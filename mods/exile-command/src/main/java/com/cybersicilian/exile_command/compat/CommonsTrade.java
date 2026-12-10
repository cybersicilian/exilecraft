package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_commons.world.TownShop;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/**
 * The Commons side of the post's trade orders (#1926), through Commons' read API: the town's links
 * ({@link TownLinks#linksOf}), the last day's flows ({@link TownLinks#flowsOf}) and its keep levels
 * ({@link Settlement#keeps}, {@link Settlement#setKeep}). A keep level changes the next day's {@link TownTrade} haul.
 * Loaded only with Commons.
 */
public final class CommonsTrade {
    private CommonsTrade() {}

    /** The book of the town round {@code post}, or empty when it stands in none. */
    public static Optional<TradeNetwork.Book> book(ServerLevel level, BlockPos post) {
        SettlementData data = SettlementData.get(level.getServer());
        return data.townAt(level, post).map(t -> new TradeNetwork.Book(TownLinks.linksOf(data, t.settlement.id).size(), rows(t.settlement)));
    }

    /**
     * The goods the town holds, wants, keeps back or traded on the last day, most held first, at most
     * {@link TradeNetwork#MAX_ROWS}.
     */
    static List<TradeNetwork.Row> rows(Settlement s) {
        Map<String, int[]> day = new HashMap<>(); // good -> {sent, got}
        for (TownTrade.Shipment sh : TownLinks.flowsOf(s.id)) {
            int[] f = day.computeIfAbsent(sh.commodity(), k -> new int[2]);
            if (sh.from().equals(s.id)) f[0] += sh.units();
            else f[1] += (int) Math.round(sh.received());
        }
        List<TradeNetwork.Row> out = new ArrayList<>();
        for (Commodity c : DailyTick.goods.all()) {
            int stock = (int) Math.floor(s.market.stock(c.id())), target = (int) Math.ceil(s.target(c)), keep = s.keep(c);
            int[] f = day.getOrDefault(c.id(), new int[2]);
            if (stock <= 0 && target <= 0 && keep <= 0 && f[0] == 0 && f[1] == 0) continue;
            String icon = TownShop.goods(c.id()).map(i -> BuiltInRegistries.ITEM.getKey(i).toString()).orElse("");
            out.add(new TradeNetwork.Row(c.id(), icon, stock, target, keep, f[0], f[1]));
        }
        out.sort(Comparator.comparingInt(TradeNetwork.Row::stock).reversed());
        return out.size() > TradeNetwork.MAX_ROWS ? List.copyOf(out.subList(0, TradeNetwork.MAX_ROWS)) : out;
    }

    /** Sets a good's keep level for the town round {@code post}; false when there is no town there or no such good. */
    public static boolean setKeep(ServerLevel level, BlockPos post, String good, int keep) {
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> town = data.townAt(level, post);
        if (town.isEmpty() || DailyTick.goods.get(good).isEmpty()) return false;
        town.get().settlement.setKeep(good, keep);
        data.setDirty();
        return true;
    }
}
