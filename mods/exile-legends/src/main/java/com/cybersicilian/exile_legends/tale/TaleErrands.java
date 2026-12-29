package com.cybersicilian.exile_legends.tale;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.ask.Stars;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.ask.AskStars;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Errands out of a person's own story (#3583): what {@link TaleAsks} says someone in a {@link Tale} wants, as an
 * {@link Ask} with stars, marked over their head and kept on the quest tracker once taken on. Handing it in moves the
 * tale. Pay is the asker's own coin. A peace gift is asked only of the character making the peace, and pays in peace.
 * Who took one on is kept in the tale, so it leaves every tracker the moment the tale ends.
 */
final class TaleErrands {
    private static final String KEY = "exile_legends.tale.";
    /** The dearest good (copper a unit, at its base) anyone is expected to give for peace. */
    private static final double GIFT_WORTH = 40;

    private TaleErrands() {}

    static final Asks.Source SOURCE = new Asks.Source() {
        @Override
        public Collection<Ask> of(ServerPlayer player, Entity giver) {
            return giver instanceof TownspersonEntity e && !e.isSleeping()
                    ? job(player, e.getUUID()).map(j -> List.of(ask(player, j))).orElse(List.of()) : List.of();
        }

        @Override
        public boolean canHandIn(ServerPlayer player, Ask ask) {
            return carries(player, ask.want(), ask.amount());
        }

        @Override
        public boolean handIn(ServerPlayer player, Entity giver, Ask ask) {
            return job(player, giver.getUUID()).filter(j -> id(j).equals(ask.id())).flatMap(j -> give(player, j)).isPresent();
        }

        @Override
        public void take(ServerPlayer player, Entity giver, Ask ask) {
            job(player, giver.getUUID()).filter(j -> id(j).equals(ask.id())).ifPresent(j -> takeOn(player, j));
        }

        @Override
        public Collection<Asks.Held> held(ServerPlayer player) {
            return TaleErrands.held(player);
        }
    };

    /** Something asked: the tale, where, by whom, and what. */
    record Job(Tale tale, SettlementData.Town town, Townsperson asker, TaleAsks.Want want) {}

    /** A good fit for a peace gift: one the economy has items for, and not a fortune. */
    static boolean fit(String good) {
        return EconomyData.tag(good).isPresent() && DailyTick.goods.get(good).filter(c -> c.baseValue() <= GIFT_WORTH).isPresent();
    }

    /** What {@code who} asks of {@code player} out of the tale they are in. */
    static Optional<Job> job(ServerPlayer player, UUID who) {
        List<Tale> tales = FolkData.get(player.server).tales;
        return tales.isEmpty() ? Optional.empty() : TaleRules.of(tales, who).flatMap(t -> job(player, t))
                .filter(j -> j.asker().id.equals(who));
    }

    private static Optional<Job> job(ServerPlayer player, Tale t) {
        if (t.kind == Tale.Kind.DEBT || t.kind == Tale.Kind.FEUD && t.gift.isEmpty()) return Optional.empty();
        UUID me = Characters.id(player);
        if (t.kind == Tale.Kind.FEUD && !me.equals(t.broker)) return Optional.empty();
        Optional<SettlementData.Town> town = Towns.town(player.server, t.town);
        if (town.isEmpty()) return Optional.empty();
        Settlement s = town.get().settlement;
        Optional<TaleAsks.Want> want = TaleAsks.want(t, s, DailyTick.professions, Towns.day(player.server))
                .filter(w -> EconomyData.tag(w.good()).isPresent());
        return want.flatMap(w -> s.person(w.asker()))
                .filter(p -> eligible(t, p.relationship(me)))
                .map(p -> new Job(t, town.get(), p, want.get()));
    }

    /** Peace gifts require the same trust as a spoken pledge; other errands remain available at Neutral. */
    static boolean eligible(Tale t, int regard) {
        return regard >= (t.kind == Tale.Kind.FEUD ? TaleRules.trusts(t) : Relationship.Level.NEUTRAL.from);
    }

    private static String id(Job j) {
        return "exile_legends:tale_" + j.tale().kind.id() + ":" + j.tale().id + ":" + j.tale().helped;
    }

    private static long worth(Job j) {
        Settlement s = j.town().settlement;
        Optional<Commodity> c = DailyTick.goods.get(j.want().good());
        return c.map(x -> j.want().units() * s.market.price(x, s.target(x))).orElse(0L);
    }

    private static Ask ask(ServerPlayer player, Job j) {
        Tale t = j.tale();
        long day = Towns.day(player.server);
        int days = switch (t.kind) {
            case FEUD -> TaleRules.FEUD_DAYS;
            case BLAME -> TaleRules.BLAME_DAYS;
            case DEBT, VOW -> 0;
        };
        long due = days == 0 ? Long.MAX_VALUE : WorldCalendar.today(player.server) + Math.max(0, t.since + days - day);
        int stars = AskStars.table(player.server).rate(new Stars.Effort(Ask.Kind.DELIVERY, 0, worth(j), days == 0 ? 30 : days));
        return new Ask(Ask.Kind.DELIVERY, id(j), j.asker().id, t.town, j.want().good(), j.want().units(), 0, due, stars);
    }

    static boolean ready(ServerPlayer player, Job j) {
        return carries(player, j.want().good(), j.want().units());
    }

    static Component goods(Job j) {
        return TownShop.goods(j.want().good()).<Component>map(Item::getDescription).orElse(Component.literal(j.want().good()));
    }

    /** The player means to see to it: it goes on their tracker until it is done or the tale ends. */
    static void takeOn(ServerPlayer player, Job j) {
        if (j.tale().takers.add(Characters.id(player))) FolkData.get(player.server).setDirty();
    }

    /** Hands over what was asked. Empty when the player is short; else the coin they were paid. */
    static Optional<Long> give(ServerPlayer player, Job j) {
        Tale t = j.tale();
        TagKey<Item> tag = EconomyData.tag(j.want().good()).orElse(null);
        if (tag == null || !ready(player, j)
                || job(player, j.asker().id).filter(current -> id(current).equals(id(j))).isEmpty()) return Optional.empty();
        long pay = 0;
        if (t.kind != Tale.Kind.FEUD) {
            Stars.Table stars = AskStars.table(player.server);
            pay = Errand.pay(worth(j), stars.step(ask(player, j).stars()).pay(), j.asker().purse);
        }
        take(player.getInventory(), tag, j.want().units());
        j.asker().purse -= pay;
        if (pay > 0) Purse.add(player, pay);
        FolkData data = FolkData.get(player.server);
        UUID me = Characters.id(player);
        String name = Characters.name(player);
        for (TaleRules.Turn turn : TaleAsks.given(t, TaleHooks.view(player.server, j.town().settlement, data,
                Towns.day(player.server)), me, name)) {
            if (turn.what().equals("brokered")) TaleHooks.madePeace(player.server, j.town(), t, me, name);
            else TaleHooks.chronicle(player.server, j.town(), t, turn.what(), name);
        }
        t.takers.clear();
        j.asker().feel(me, Relationship.Event.WORK_ORDER_DONE);
        data.setDirty();
        SettlementData.get(player.server).setDirty();
        return Optional.of(pay);
    }

    /** Everything from a tale on the player's tracker: what they took on, and peace half made. */
    private static List<Asks.Held> held(ServerPlayer player) {
        UUID me = Characters.id(player);
        List<Asks.Held> out = new ArrayList<>();
        for (Tale t : FolkData.get(player.server).tales) {
            boolean peace = t.kind == Tale.Kind.FEUD && t.agreed != null && me.equals(t.broker);
            if (!t.open() || !peace && !t.takers.contains(me)) continue;
            Component where = Component.literal(Towns.town(player.server, t.town).map(x -> x.settlement.name).orElse(""));
            Optional<Job> job = job(player, t);
            if (job.isPresent()) {
                Job j = job.get();
                ItemStack icon = TownShop.goods(j.want().good()).map(i -> new ItemStack(i, j.want().units())).orElse(ItemStack.EMPTY);
                out.add(new Asks.Held(ask(player, j), Component.translatable(KEY + "tracker." + t.kind.id(),
                        t.a.equals(j.asker().id) ? t.aName : t.bName, t.detail), where, icon, ready(player, j)));
            } else if (peace && t.gift.isEmpty()) {
                long due = WorldCalendar.today(player.server) + Math.max(0, t.since + TaleRules.FEUD_DAYS - Towns.day(player.server));
                out.add(new Asks.Held(new Ask(Ask.Kind.ERRAND, "tale:" + t.id, t.other(t.agreed), t.town, "peace", 1, 0, due),
                        Component.translatable(KEY + "tracker", t.otherName(t.agreed)), where,
                        new ItemStack(Items.WHITE_BANNER), true));
            }
        }
        return out;
    }

    private static boolean carries(ServerPlayer player, String good, int units) {
        TagKey<Item> tag = EconomyData.tag(good).orElse(null);
        if (tag == null) return false;
        Inventory inv = player.getInventory();
        for (int i = 0, n = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(tag) && (n += s.getCount()) >= units) return true;
        }
        return false;
    }

    private static void take(Inventory inv, TagKey<Item> tag, int units) {
        for (int i = 0; i < inv.getContainerSize() && units > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(tag)) continue;
            int n = Math.min(units, s.getCount());
            s.shrink(n);
            units -= n;
        }
    }
}
