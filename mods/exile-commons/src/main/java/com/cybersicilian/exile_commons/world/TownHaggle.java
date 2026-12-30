package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.folk.Haggle;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.town.HaggleMemory;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.Haggling;
import com.cybersicilian.exile_core.shop.ShopCounter;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.TradePerks;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.tongue.Hearing;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Townsfolk haggle (#2280, docs/plans/town-npc-life.md): the ask on an offer's card at their counter
 * ({@link Haggling}) is answered by who they are and how the customer stands with them ({@link Haggle}). Their temper
 * is theirs for life; their people's trade custom comes from the tongue they were born to; the give moves with their
 * mood, their regard for the customer, the customer's Bartering, and the tongue the haggle is in. A deal taken is
 * written into the visit's stall, so the price holds until the window closes. An offence costs regard for a few
 * days and comes back after; a fixed-price people remembers the ask and will not talk prices for a week
 * ({@link HaggleMemory}, saved with the person).
 *
 * <p>The haggle is in the trader's own tongue when the customer knows it at least as well as the trader knows
 * common; otherwise it goes through common at the trader's fluency in it, or a hired interpreter's.
 */
public final class TownHaggle implements Haggling.Trader {
    /** The Diary trigger a people's custom is taught under, once each; its subject is the custom's name in lower case. */
    public static final String CUSTOM_HINT = "exile_commons:trade_custom";
    public static final String SKILL = "bartering";

    /** Percent off agreed on an offer this visit; gone with the offer when the window closes. */
    private static final Map<MerchantOffer, Integer> AGREED = Collections.synchronizedMap(new WeakHashMap<>());
    /** A people's custom set by hand, by tongue id: a pack's own word on a people, or a test's. */
    private static final Map<String, Haggle.Custom> PINNED = new ConcurrentHashMap<>();

    private TownHaggle() {}

    static void init() {
        Haggling.answer(new TownHaggle());
    }

    /** Sets (or with null, frees) the custom of the people born to {@code tongue}, over the one its seed gives. */
    public static void pin(String tongue, @Nullable Haggle.Custom custom) {
        if (custom == null) PINNED.remove(tongue);
        else PINNED.put(tongue, custom);
    }

    /** The trade custom of a townsperson's people: pinned, else from the world's seed and the tongue they were born to. */
    public static Haggle.Custom custom(ServerLevel level, SettlementData.Town town, Townsperson p) {
        String people = TownTongues.speakerTongue(level, town, p).map(Tongue::id).orElse("");
        Haggle.Custom pinned = PINNED.get(people);
        return pinned != null ? pinned : Haggle.custom(level.getServer().overworld().getSeed() * 31 + people.hashCode());
    }

    /** What {@code p} remembers of haggling with {@code who}, with a spent offence forgiven first. */
    public static HaggleMemory memory(Townsperson p, UUID who, long day) {
        HaggleMemory m = p.haggles.computeIfAbsent(who, k -> new HaggleMemory());
        forgive(p, who, m, day);
        return m;
    }

    private static void forgive(Townsperson p, UUID who, HaggleMemory m, long day) {
        if (m.warmth != 0 && day > m.roundDay) {
            p.relationships.put(who, Regard.clamp(p.relationship(who) - m.warmth));
            m.warmth = 0;
        }
        if (m.sourBy > 0 && day >= m.sourUntil) {
            p.relationships.put(who, Regard.clamp(p.relationship(who) + m.sourBy));
            m.sourBy = 0;
        }
    }

    /** Each dawn: offences whose days are up are forgiven, and memories with nothing left in them are dropped. */
    static void dawn(SettlementData.Town town) {
        long day = town.settlement.day;
        for (Townsperson p : town.settlement.people) {
            p.haggles.forEach((who, m) -> forgive(p, who, m, day));
            p.haggles.values().removeIf(m -> m.blank(day));
        }
    }

    /** The customer talked with them about something other than the shop: tea before business. */
    static void spoke(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        e.talkTown(level).ifPresent(town -> e.talkPerson(level).ifPresent(p -> {
            HaggleMemory m = memory(p, Characters.id(player), town.settlement.day);
            if (m.spokeDay != town.settlement.day) {
                m.spokeDay = town.settlement.day;
                SettlementData.get(level.getServer()).setDirty();
            }
        }));
    }

    /** The shop opened: how this keeper's people trade stands as a card the first time each custom is met. */
    static void met(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        e.talkTown(level).ifPresent(town -> e.talkPerson(level).ifPresent(p ->
                ExileHints.fire(player, CUSTOM_HINT, custom(level, town, p).name().toLowerCase(Locale.ROOT))));
    }

    @Override
    public boolean keeps(ServerPlayer p, MerchantMenu m) {
        return TownShop.trading(p).isPresent();
    }

    @Override
    public int[] terms(ServerPlayer p, MerchantMenu m) {
        TownShop.Stall stall = stall(p);
        int[] out = new int[m.getOffers().size()];
        for (int i = 0; i < out.length; i++) {
            MerchantOffer o = m.getOffers().get(i);
            Integer agreed = AGREED.get(o);
            out[i] = agreed != null ? (TradePerks.secondAsk(p) ? agreed : Haggling.discount(agreed)) : stall != null && sold(stall, o) ? Haggling.OPEN : Haggling.SHUT;
        }
        return out;
    }

    /** Whether the stall sells this offer to the customer: a lot of the town's goods, or one of the keeper's wares. */
    private static boolean sold(TownShop.Stall stall, MerchantOffer o) {
        ShopLots.Lot lot = stall.lots().get(o);
        if (lot != null) return lot.side() == ShopLots.Side.SELLS;
        TownShop.WareLot ware = stall.wares().get(o);
        return ware != null && !ware.bought();
    }

    @Nullable
    private static TownShop.Stall stall(ServerPlayer player) {
        for (TownspersonEntity e : player.serverLevel().getEntitiesOfClass(TownspersonEntity.class,
                player.getBoundingBox().inflate(12), e -> e.getTradingPlayer() == player)) {
            return e.stall();
        }
        return null;
    }

    @Override
    public Haggle.Reply ask(ServerPlayer player, MerchantMenu m, int offer, int percent) {
        Optional<Map.Entry<SettlementData.Town, Townsperson>> trading = TownShop.trading(player);
        TownShop.Stall stall = stall(player);
        if (trading.isEmpty() || stall == null) return new Haggle.Reply(Haggle.Answer.REFUSED, 0, 0, 0);
        SettlementData.Town town = trading.get().getKey();
        Townsperson p = trading.get().getValue();
        ServerLevel level = player.serverLevel();
        Haggle.Custom custom = custom(level, town, p);
        MerchantOffer current = m.getOffers().get(offer);
        int prior = AGREED.getOrDefault(current, Haggling.OPEN);
        if (!sold(stall, current) || !Haggling.negotiable(prior) || (prior < Haggling.SHUT && !TradePerks.secondAsk(player)))
            return new Haggle.Reply(Haggle.Answer.REFUSED, 0, 0, 0);
        Haggle.Reply reply = answer(town, p, Characters.id(player), custom, buyer(player, m, town, p), percent);
        if (reply.answer() == Haggle.Answer.TAKEN && reply.percent() > 0) {
            MerchantOffer fresh = deal(stall, offer, reply.percent());
            m.getOffers().set(offer, fresh);
            int previous = Haggling.discount(prior);
            int total = previous + Math.round((100 - previous) * reply.percent() / 100f);
            AGREED.put(fresh, Haggling.settled(total, previous == 0 && TradePerks.secondAsk(player)));
        }
        SettlementData.get(level.getServer()).setDirty();
        return reply;
    }

    /**
     * The trader's answer to an ask, with what they remember: no talk of prices while a fixed-price people still
     * remembers an ask; one counter a day; an offence takes regard now and gives it back when its days are up.
     */
    static Haggle.Reply answer(SettlementData.Town town, Townsperson p, UUID who, Haggle.Custom custom, Haggle.Buyer buyer,
                               int percent) {
        long day = town.settlement.day;
        HaggleMemory mem = memory(p, who, day);
        if (mem.fixedUntil > day) return new Haggle.Reply(Haggle.Answer.REFUSED, 0, 0, 0);
        Haggle.Reply reply = Haggle.answer(Haggle.temper(p.id), custom, (int) Math.round(p.needs.mood()), buyer, percent,
                mem.counteredDay == day);
        switch (reply.answer()) {
            case COUNTERED -> mem.counteredDay = day;
            case OFFENDED -> {
                int before = p.relationship(who), after = Regard.clamp(before + reply.goodwill());
                p.relationships.put(who, after);
                mem.sourBy += before - after;
                mem.sourUntil = Math.max(mem.sourUntil, day + reply.sourDays());
                if (custom == Haggle.Custom.FIXED_PRICE) {
                    mem.fixedUntil = day + Haggle.FIXED_REMEMBERED_DAYS;
                    mem.fixedAsk = percent;
                }
            }
            default -> { }
        }
        return reply;
    }

    /** The customer as the trader sees them at the counter. */
    static Haggle.Buyer buyer(ServerPlayer player, MerchantMenu m, SettlementData.Town town, Townsperson p) {
        return buyer(player, town, p, goodsOn(ShopCounter.of(m)));
    }

    static Haggle.Buyer buyer(ServerPlayer player, SettlementData.Town town, Townsperson p, boolean goods) {
        ServerLevel level = player.serverLevel();
        UUID who = Characters.id(player);
        Optional<Tongue> tongue = TownTongues.speakerTongue(level, town, p);
        double known = tongue.map(t -> Hearing.known(player, t)).orElse(1.0);
        double common = TownTongues.hasInterpreter(player, town.settlement.id) ? 1.0 : Math.max(0, p.commonFluency);
        boolean home = tongue.isEmpty() || known >= common;
        boolean kin = tongue.filter(t -> Hearing.born(player, t)).isPresent();
        int bartering = Skill.byId(SKILL).map(s -> ExileSkills.level(player, s)).orElse(0);
        HaggleMemory mem = memory(p, who, town.settlement.day);
        return new Haggle.Buyer(p.relationship(who), bartering, home ? known : common, home,
                mem.spokeDay == town.settlement.day, kin, goods);
    }

    /** Goods, not coins, set out on the counter: the customer means to pay in kind. */
    private static boolean goodsOn(Container counter) {
        for (int i = 0; i < counter.getContainerSize(); i++) {
            ItemStack s = counter.getItem(i);
            if (!s.isEmpty() && Purse.value(s) == 0) return true;
        }
        return false;
    }

    /** Writes a deal into the stall: the offer at its new price in the window's list, its lot or ware repriced with it. */
    private static MerchantOffer deal(TownShop.Stall stall, int index, int percent) {
        MerchantOffer old = stall.offers().get(index);
        ShopLots.Lot lot = stall.lots().get(old);
        TownShop.WareLot ware = stall.wares().get(old);
        if (lot == null && ware == null) return old;
        long copper = lot != null ? ShopLots.off(lot, percent).copper() : ware.discount(percent).copper();
        MerchantOffer fresh = TownShop.repriced(old, copper);
        if (old.isOutOfStock()) fresh.setToOutOfStock();
        stall.offers().set(index, fresh);
        if (lot != null) {
            stall.lots().remove(old);
            stall.lots().put(fresh, ShopLots.off(lot, percent));
        } else {
            stall.wares().remove(old);
            stall.wares().put(fresh, ware.discount(percent));
        }
        return fresh;
    }

    static void callBack(TownShop.Stall stall, ServerPlayer customer, UUID person) {
        if (!TradePerks.calledBack(customer, person)) return;
        for (int i = 0; i < stall.offers().size(); i++) {
            MerchantOffer o = stall.offers().get(i);
            if (!sold(stall, o) || o.isOutOfStock()) continue;
            ShopLots.Lot lot = stall.lots().get(o);
            TownShop.WareLot ware = stall.wares().get(o);
            if (lot != null ? ShopLots.off(lot, 10).copper() >= lot.copper()
                    : ware.discount(10).copper() >= ware.copper()) continue;
            deal(stall, i, 10);
            TradePerks.honoured(customer);
            return;
        }
    }
}
