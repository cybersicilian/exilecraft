package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.town.Festivals;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.dead.DeadData;
import com.cybersicilian.exile_legends.dead.Departed;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The news a town pins up beside its asks, every line read from its real state: the watch's warning while the town feels
 * unsafe, a feast, its newly dead, a trade it has a workroom for and nobody to fill, what its market pays well for, and
 * beds to let. Read, not taken; the goods notice is a want a trader can answer at any stall.
 */
final class TownNotices {
    /** A town below this safety posts its watch's warning. */
    static final double UNSAFE = 35;
    /** A good is worth a notice from this many times its everyday price. */
    static final double DEAR = 1.4;
    /** Days a death stays on the board. */
    static final long MOURNED = 3;
    /** The most notices of one sort. */
    private static final int EACH = 2;

    private TownNotices() {}

    static List<Poster> of(MinecraftServer server, SettlementData.Town town) {
        Settlement s = town.settlement;
        long today = Towns.day(server);
        List<Poster> out = new ArrayList<>();
        if (!s.people.isEmpty() && s.safetyWithGuards() < UNSAFE) {
            out.add(Poster.notice("watch", new ItemStack(Items.BELL), ItemStack.EMPTY, s.name));
        }
        if (Festivals.festive(town.lastDay.get(Festivals.LAST), today)) {
            out.add(Poster.notice("feast", new ItemStack(Items.CAKE), ItemStack.EMPTY, s.name));
        }
        hands(s, out);
        prices(s, out);
        if (s.freeBeds > 0 && !s.people.isEmpty()) {
            out.add(Poster.notice("beds", new ItemStack(Items.RED_BED), ItemStack.EMPTY, s.freeBeds, s.name));
        }
        DeadData.get(server).ofTown(s.id).stream().filter(d -> today - d.diedDay >= 0 && today - d.diedDay <= MOURNED)
                .max(Comparator.comparingLong((Departed d) -> d.diedDay))
                .ifPresent(d -> out.add(Poster.notice("dead", new ItemStack(Items.CANDLE), ItemStack.EMPTY, d.name)));
        return out;
    }

    /** Trades the town has room for and too few hands in: the emptiest first. */
    private static void hands(Settlement s, List<Poster> out) {
        record Place(Profession trade, int room, long at) {}
        List<Place> open = new ArrayList<>();
        for (Profession p : DailyTick.professions.values()) {
            int room = s.rooms.getOrDefault(p.workRoom(), 0) * Settlement.WORKERS_PER_ROOM;
            long there = s.people.stream().filter(x -> x.profession != null && DailyTick.professions.containsKey(x.profession)
                    && DailyTick.professions.get(x.profession).workRoom() == p.workRoom()).count();
            long same = s.people.stream().filter(x -> p.id().equals(x.profession)).count();
            if (room > there && same == 0) open.add(new Place(p, (int) (room - there), there));
        }
        open.sort(Comparator.comparingLong(Place::at).thenComparing(x -> x.trade().id()));
        for (Place x : open.subList(0, Math.min(EACH, open.size()))) {
            out.add(Poster.notice("hands", ReeveHooks.picture(x.trade().product()).orElseGet(() -> new ItemStack(Items.IRON_SHOVEL)),
                    ItemStack.EMPTY, Component.translatableWithFallback("exile_commons.trade." + x.trade().id(),
                            x.trade().id().replace('_', ' ')), x.room(), s.name));
        }
    }

    /** Goods the town's own market pays well above their everyday price for now, the dearest first. */
    private static void prices(Settlement s, List<Poster> out) {
        record Dear(Commodity good, long price, double times) {}
        List<Dear> dear = new ArrayList<>();
        for (Commodity c : DailyTick.goods.all()) {
            if (c.minTier().ordinal() > s.tier.ordinal() || s.target(c) <= 0) continue;
            long price = s.market.price(c, s.target(c));
            double times = price / Math.max(1.0, c.baseValue() * Market.priceLevel());
            if (times >= DEAR) dear.add(new Dear(c, price, times));
        }
        dear.sort(Comparator.comparingDouble(Dear::times).reversed().thenComparing(d -> d.good().id()));
        int shown = 0;
        for (Dear d : dear) {
            ItemStack picture = ReeveHooks.picture(d.good().id()).orElse(ItemStack.EMPTY);
            if (picture.isEmpty() || shown++ >= EACH) continue;
            out.add(Poster.notice("prices", picture, ItemStack.EMPTY, Component.translatableWithFallback(
                    "commodity.exile_legends." + d.good().id(), d.good().id().replace('_', ' ')),
                    Coins.format(d.price())));
        }
    }
}
