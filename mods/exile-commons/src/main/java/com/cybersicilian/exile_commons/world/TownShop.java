package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.resident.StockActs;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.CutItems;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.alchemy.SenseVerbs;
import com.cybersicilian.exile_commons.commission.Commission;
import com.cybersicilian.exile_commons.commission.CommissionData;
import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.resident.verbs.Wares;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.trade.LocalMarket;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile.rules.body.Hygiene;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_core.shop.CounterTrade;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.Grime;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.cybersicilian.exile_core.skills.TradePerks;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Townspeople keep shop for their trade (Ian, 2026-11-29): a worker sells their trade's product out of the town's
 * stock and buys the inputs it uses with the town's treasury, at the town market's prices in pack coins
 * ({@link ShopLots}). What anyone sells is priced by their mood, as their Happiness line says (#1801). Goods their
 * town is too small to trade in are not offered. The offers are vanilla
 * {@link MerchantOffer}s, so a townsperson's own trade window (Exile Core's shop), Fuzs' Trading Post and anything
 * else that trades with a {@link net.minecraft.world.item.trading.Merchant} all see the same shop. A specialist also
 * keeps their own shop: the town goods they deal in and their wares ({@link ResidentDefinition.Ware}). Someone
 * with no trade hawks a small basket of what the town has to spare (#2280).
 *
 * <p>A commodity is a tag of goods; a shopkeeper deals in the tag's first item. Selling any other item of the tag
 * goes through the shop counter, which takes every market good ({@code MarketBuyer}).
 */
public final class TownShop {
    /** One visit's offers and the lot or ware behind each, built at game time {@code builtAt}. */
    public record Stall(MerchantOffers offers, Map<MerchantOffer, ShopLots.Lot> lots, Map<MerchantOffer, WareLot> wares,
                        long builtAt) {
        static Stall empty(long at) {
            return new Stall(new MerchantOffers(), new IdentityHashMap<>(), new IdentityHashMap<>(), at);
        }
    }

    /**
     * A specialist's ware on offer this visit: its key in the town's daily tally and what one sale pays; {@code bought}
     * when the townsperson buys it from the customer (a trade's {@code buys}, #1537), so the treasury pays it out.
     */
    public record WareLot(String key, long copper, boolean bought, long limit, int perDay) {
        public WareLot(String key, long copper, boolean bought) {
            this(key, copper, bought, bought ? Long.MAX_VALUE : 1, Integer.MAX_VALUE);
        }
        public WareLot(String key, long copper) { this(key, copper, false); }

        WareLot discount(int percent) {
            long price = ShopLots.charge(ShopLots.off(copper, percent), limit, true);
            return new WareLot(key, price, false, limit, perDay);
        }
    }

    /** A content mod's reason a person's shop is shut today (an envoy's, while its faction is hostile, #1281). */
    @FunctionalInterface
    public interface Closure {
        boolean closed(ServerLevel level, SettlementData.Town town, Townsperson person);
    }

    /** Told of every sale at a person's shop, after the goods and coins moved (a faction's standing, #1281). */
    @FunctionalInterface
    public interface SaleListener {
        void sold(ServerLevel level, SettlementData.Town town, Townsperson person, @Nullable Player customer);
    }

    /**
     * A content mod's per-buyer gate on one of a specialist's wares (#3307): e.g. a core faction quartermaster hides
     * wares whose rank exceeds the buyer's held rank. When {@code customer} is null, return true to hide buyer-gated
     * wares from a buyerless display.
     */
    @FunctionalInterface
    public interface WareGate {
        boolean hidden(ServerLevel level, SettlementData.Town town, Townsperson person, @Nullable Player customer,
                       ResidentDefinition.Ware ware);
    }

    private static final List<Closure> CLOSURES = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final List<SaleListener> SALES = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final List<WareGate> WARE_GATES = new java.util.concurrent.CopyOnWriteArrayList<>();

    private TownShop() {
    }

    /** Mod init (#2514): townsfolk answer for their shop counter (#2508) and post everyday errands (#2279). */
    public static void init() {
        com.cybersicilian.exile_core.skills.CounterCredit.register(new TownCredit());
        CounterTrade.answer(new CounterParty());
        TownHaggle.init();   // their prices can be talked down, by temper, custom and tongue (#2280)
        TownErrands.init();
    }

    public static void closeWhen(Closure closure) { CLOSURES.add(java.util.Objects.requireNonNull(closure)); }

    public static void onSale(SaleListener listener) { SALES.add(java.util.Objects.requireNonNull(listener)); }

    public static void hideWareWhen(WareGate gate) { WARE_GATES.add(java.util.Objects.requireNonNull(gate)); }

    /** Whether a content mod has shut this person's shop: it offers nothing, to a trade window or a Trading Post. */
    public static boolean closed(ServerLevel level, SettlementData.Town town, Townsperson person) {
        for (Closure c : CLOSURES) if (c.closed(level, town, person)) return true;
        return false;
    }

    static boolean hiddenFor(ServerLevel level, SettlementData.Town town, Townsperson person, @Nullable Player customer,
                             ResidentDefinition.Ware ware) {
        for (WareGate g : WARE_GATES) if (g.hidden(level, town, person, customer, ware)) return true;
        return false;
    }

    /**
     * The stall at list price for display. A local keeper can take goods at the counter even with no offers.
     */
    public static Stall open(ServerLevel level, UUID person) { return open(level, person, null); }

    public static Stall open(ServerLevel level, UUID person, @Nullable Player customer) {
        var resident = SettlementData.get(level.getServer()).resident(person).orElse(null);
        SettlementData.Town town = resident == null ? null : resident.town();
        Townsperson p = resident == null ? null : resident.person();
        if (p == null || closed(level, town, p)) return Stall.empty(level.getGameTime());
        TownStock.refresh(level, town);
        return price(level, town, p, customer, TownShops.keepers(level, town), LocalMarket.keeper(town.settlement));
    }

    /** Visit loaded counters in one request. Share the stock read and roster, never the customer's offers. */
    public static void visit(ServerPlayer player, SettlementData.Town town,
                             java.util.function.BiConsumer<Entity, MerchantOffers> visitor) {
        ServerLevel level = player.serverLevel();
        if (shunned(player)) return;
        TownStock.refresh(level, town);
        var roster = TownShops.keepers(level, town);
        var keeper = LocalMarket.keeper(town.settlement);
        UUID who = Characters.id(player);
        for (Townsperson p : town.settlement.people) {
            Entity body = level.getEntity(p.id);
            if (body == null || !body.isAlive() || (!TradePerks.serves(player,p.id) && !Regard.trades(p.relationship(who))) || closed(level, town, p)) continue;
            if (body instanceof TownspersonEntity e) {
                if (e.isBound() || e.isBaby() || e.isSleeping() || e.refusesTalk(level, player)
                        || e.getTradingPlayer() != null && e.getTradingPlayer() != player
                        || !TownShops.open(level, town, p.id)) continue;
            } else if (!(body instanceof Mob mob && ResidentBodies.isBody(mob))) continue;
            var offers = price(level, town, p, player, roster, keeper).offers();
            if ((p == keeper && body instanceof TownspersonEntity) || offers.stream().anyMatch(o -> !o.isOutOfStock())) {
                visitor.accept(body, offers);
            }
        }
    }

    private static Stall price(ServerLevel level, SettlementData.Town town, Townsperson p, @Nullable Player customer,
                               Map<UUID, ShopRoster.Kind> roster, @Nullable Townsperson keeper) {
        town.rollWares(town.settlement.day);
        Stall stall = listPrices(level, town, p, customer, roster, keeper);
        check(level, town, stall);
        return stall;
    }

    /** Shared list prices. Remote readers must not refresh stores, reserve goods or advance daily counters. */
    static Stall listPrices(ServerLevel level, SettlementData.Town town, Townsperson p, @Nullable Player customer,
                            Map<UUID, ShopRoster.Kind> roster, @Nullable Townsperson keeper) {
        Stall stall = Stall.empty(level.getGameTime());
        Settlement s = town.settlement;
        UUID who = customer == null ? null : Characters.id(customer);
        if (who != null && !TradePerks.serves(customer,p.id) && !Regard.trades(p.relationship(who))) return stall;   // a hostile regard shuts the shop (#2508)
        // Their mood, and their regard for this customer (Settlement.priceFactor), move their prices (#1801, #2508).
        double markup = markup(customer) * (who == null ? Mood.priceFactor(p.needs.mood()) : s.priceFactor(p, who));
        // Shakedown (Intimidation 45): whoever shook this keeper down today buys at a third off (law/CrimePerks).
        if (who != null) markup = com.cybersicilian.exile_commons.law.CrimePerks.shakenPrice(level, p.id, who, markup);
        // Exact Change (Precision, #2141): this customer's prices round their way, never the shopkeeper's
        boolean exact = customer != null && com.cybersicilian.exile_core.skills.Precision.exactChange(customer);
        int stockAct = ProfessionWares.townAct(level, town.center);
        // Filter before choosing today's words. A visitor can advance local supply, never another buyer's act.
        int act = customer instanceof ServerPlayer buyer ? Math.min(stockAct, Acts.of(buyer)) : stockAct;
        if (p.isSpecialist()) specialistShop(level, town, p, customer, stall, markup, exact);
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job != null) {
            // What they make they sell, whatever the town's size: a hamlet's smith still sells their ingots (2026-12-11).
            offer(stall, s, job.product(), ShopLots.Side.SELLS, markup, exact, true);
            var line = DailyTick.goods.workshops().counter(job.id());
            for (String good : line.sells()) {
                int before = stall.offers().size();
                offer(stall, s, good, ShopLots.Side.SELLS, markup, exact);
                if (before == stall.offers().size() && line.restocks().contains(good))
                    offer(stall, s, good, ShopLots.Side.BUYS, markup, exact);
            }
            for (String good : line.buys()) offer(stall, s, good, ShopLots.Side.BUYS, markup, exact);
            final double buyMarkup = markup;   // markup is reassigned above (the shakedown), so the lambda takes a copy
            job.inputs().keySet().stream().sorted().filter(id -> !line.sells().contains(id))
                    .forEach(id -> offer(stall, s, id, ShopLots.Side.BUYS, buyMarkup, exact));
        }
        if (p.profession != null) professionWares(level, town, p.profession, stall, markup, exact, act);   // the Scribe's words (#549)
        ShopRoster.Kind kind = roster.get(p.id);
        if (kind != null) TownShops.stock(level, town, kind, stall, markup, exact);
        TownShops.extras(level, town, p, stall, ShopFronts.extras(town, p.id), markup, exact);   // a bigger shop carries more
        if (stall.offers().isEmpty() && (p == keeper || p.id.equals(town.guildMerchant) || hawks(s, p))) {
            basket(stall, s, p, markup, exact, p == keeper);
        }
        if (!town.specialty.isEmpty() && (p.id.equals(town.guildMerchant) || p == keeper)) {
            String good = town.specialty;
            if (stall.lots().values().stream().noneMatch(l -> l.side() == ShopLots.Side.SELLS && l.commodity().equals(good)))
                offer(stall, s, good, ShopLots.Side.SELLS, markup, exact);
            stall.lots().forEach((o,lot) -> {
                if (lot.side() != ShopLots.Side.SELLS || !lot.commodity().equals(good)) return;
                ItemStack item = o.getResult();
                item.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                        Component.literal(s.name + " · ").append(item.getHoverName().copy()));
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        item, tag -> tag.putUUID("exile_guild",s.id));
            });
        }
        // Apply retail gates last. A basket, an import or an odd lot must not open a later technology.
        stall.offers().removeIf(offer -> {
            ShopLots.Lot lot = stall.lots().get(offer);
            if (lot == null) {
                WareLot ware = stall.wares().get(offer);
                if (ware == null || available(town, offer, ware, act)) return false;
                stall.wares().remove(offer);
                return true;
            }
            if (lot.side() != ShopLots.Side.SELLS) return false;
            Commodity c = DailyTick.goods.get(lot.commodity()).orElseThrow();
            if (c.canSupply(s.tier, act) && StockActs.open(offer.getResult(), act)) return false;
            stall.lots().remove(offer);
            return true;
        });
        if (customer instanceof ServerPlayer seller) priceHoard(stall, seller, s.market.treasury(), exact);
        // Keep the quoted volume executable for cargo bought or sold at one price.
        for (int i = 0; i < stall.offers().size(); i++) {
            MerchantOffer offer = stall.offers().get(i);
            ShopLots.Lot lot = stall.lots().get(offer);
            if (lot != null && lot.side() == ShopLots.Side.SELLS && customer instanceof ServerPlayer buyer
                    && com.cybersicilian.exile_core.skills.CaravanPerks.discounted(buyer, s.id, lot.commodity())) {
                var priced = ShopLots.bestAsk(lot);
                if (priced.copper() < lot.copper()) {
                    var replacement = repriced(offer, priced.copper());
                    stall.offers().set(i, replacement);
                    stall.lots().remove(offer);
                    stall.lots().put(replacement, priced);
                    offer = replacement;
                    lot = priced;
                }
            }
            if (lot == null || lot.uses() <= 1) continue;
            Commodity c = DailyTick.goods.require(lot.commodity());
            int uses = TradePrices.uses(s.market, c, s.target(c), lot);
            if (uses == lot.uses()) continue;
            var revised = new MerchantOffer(offer.getItemCostA(), offer.getItemCostB(), offer.getResult(),
                    0, uses, 0, 0F);
            stall.offers().set(i, revised);
            stall.lots().remove(offer);
            stall.lots().put(revised, lot.withUses(uses));
        }
        return stall;
    }

    /** Requote the displayed offer and its matching debit together, within the town's means. */
    private static void priceHoard(Stall stall, ServerPlayer seller, long funds, boolean exact) {
        double extra = ExileSkills.bonus(seller, "hoarding.coin_sell_hoard");
        if (extra <= 0) return;
        for (int i = 0; i < stall.offers().size(); i++) {
            MerchantOffer offer = stall.offers().get(i);
            ShopLots.Lot lot = stall.lots().get(offer);
            if (lot == null || lot.side() != ShopLots.Side.BUYS) continue;
            Item item = offer.getBaseCostA().getItem();
            if (!com.cybersicilian.exile_core.house.HomeCollections.stockpiled(seller,
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item))) continue;
            long pay = ShopLots.boundedPayout(Math.round(lot.copper() * (1 + extra)), lot.limit(), exact);
            if (pay <= lot.copper() || pay > funds) continue;
            var priced = new ShopLots.Lot(lot.side(), lot.commodity(), lot.units(), pay,
                    (int) Math.min(lot.uses(), funds / pay), lot.limit());
            MerchantOffer replacement = offerFor(priced, item);
            stall.offers().set(i, replacement);
            stall.lots().remove(offer);
            stall.lots().put(replacement, priced);
        }
    }

    /** Units of one good a basket holds, and the kinds of goods in it. */
    public static final int BASKET_UNITS = LocalMarket.UNITS;
    public static final int BASKET_KINDS = LocalMarket.KINDS;

    /** Whether a person is one who hawks from a basket: grown, with no trade, no post and no calling of their own. */
    static boolean hawks(Settlement s, Townsperson p) {
        return p.profession == null && p.post == null && !p.isSpecialist() && !p.employed() && !p.isChild(s.day);
    }

    /**
     * The basket of someone with no trade (#2280 part 1, #3456): they hawk what the town has to spare and ask after
     * what it is short of. Two kinds of goods at most, a small lot of each ({@link #BASKET_UNITS}) and one lot a
     * visit; which two of the town's spare goods is theirs by who they are, so two hawkers in one square carry
     * different baskets. They buy one small lot of the good the town is shortest of. It is the town's stock and the
     * town's coin, as every shop's is, at the same prices.
     */
    private static void basket(Stall stall, Settlement s, Townsperson p, double markup, boolean exact, boolean counter) {
        List<Commodity> spare = new java.util.ArrayList<>();
        ShopLots.Lot bid = null;
        double least = 1;
        for (Commodity c : DailyTick.goods.all()) {
            if (c.localOrder() || !deals(s, c.id())) continue;
            double target = s.target(c), stock = s.market.stock(c.id());
            // The local counter may sell down to the same one-day reserve as a professional shop.
            double reserve = TownWants.reserve(s, c);
            if (LocalMarket.offers(stock, target, reserve, counter)) {
                spare.add(c);
            } else if (target > 0 && stock / target < least && s.market.treasury() > 0) {
                var affordable = LocalMarket.bid(s, c, goods(c.id()).orElseThrow().getDefaultMaxStackSize(), exact);
                if (affordable.isPresent()) {
                    least = stock / target;
                    bid = affordable.get();
                }
            }
        }
        spare.sort(java.util.Comparator.comparing(Commodity::id));
        int first = spare.isEmpty() ? 0 : Math.floorMod(p.id.hashCode(), spare.size());
        for (int i = 0; i < Math.min(BASKET_KINDS, spare.size()); i++) {
            Commodity c = spare.get((first + i) % spare.size());
            Item item = goods(c.id()).orElseThrow();
            ShopLots.sells(s.market, c, s.target(c), Math.min(BASKET_UNITS, item.getDefaultMaxStackSize()), markup,
                    TownWants.reserve(s, c), exact)
                    .ifPresent(l -> lot(stall, l.withUses(1), item));
        }
        if (bid != null) lot(stall, bid.withUses(1),
                goods(bid.commodity()).orElseThrow());
    }

    private static void lot(Stall stall, ShopLots.Lot l, Item item) {
        MerchantOffer o = offerFor(l, item);
        stall.offers().add(o);
        stall.lots().put(o, l);
    }

    /**
     * Whether a person keeps a shop at all: there is something they deal in here, even while it is sold out or the
     * town has none to spare. Their talk offers the shop, and speaks of their prices, only then.
     */
    public static boolean keeps(ServerLevel level, UUID person) {
        return keeps(level, person, town -> TownShops.keepers(level, town));
    }

    static boolean keeps(ServerLevel level, UUID person,
                         java.util.function.Function<SettlementData.Town, Map<UUID, ShopRoster.Kind>> roster) {
        var resident = SettlementData.get(level.getServer()).resident(person).orElse(null);
        SettlementData.Town town = resident == null ? null : resident.town();
        Townsperson p = resident == null ? null : resident.person();
        if (p == null || closed(level, town, p)) return false;
        Settlement s = town.settlement;
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job != null && (deals(s, job.product(), true) || job.inputs().keySet().stream().anyMatch(c -> deals(s, c)))) return true;
        if (ProfessionWares.of(p.profession).isPresent()) return true;   // a trade with its own stock (#549)
        if (person.equals(town.guildMerchant) || p == LocalMarket.keeper(s)) return true;   // the sell and barter counter stays even if the shelves are bare
        if (roster.apply(town).containsKey(person)) return true;   // one of the town's roster shops (#2281)
        if (hawks(s, p)) {   // no trade: they keep a basket while there is something in it or something to ask for
            Stall basket = Stall.empty(level.getGameTime());
            basket(basket, s, p, 1.0, false, false);
            return !basket.offers().isEmpty();
        }
        ResourceLocation id = p.isSpecialist() ? ResourceLocation.tryParse(p.specialist) : null;
        ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
        return def != null && (def.goods().stream().anyMatch(c -> deals(s, c))
                || def.wares().stream().anyMatch(w -> carries(level, town, w))
                || Commissions.by(id).stream().anyMatch(e -> rewards(level, s, e)));
    }

    /**
     * Opens the shop of {@code keeper}, a townsperson or a specialist's other body, for {@code player}; else what they
     * say instead (serving someone, or nothing to trade right now). Empty too when they refuse the player.
     */
    public static Optional<Component> serve(ServerPlayer player, Entity keeper) {
        ServerLevel level = player.serverLevel();
        if (keeper instanceof TownspersonEntity e) {
            if (e.checkRefusal(level, player)) return Optional.empty();
            if (e.getTradingPlayer() != null && e.getTradingPlayer() != player) {
                return Optional.of(Component.translatable("exile_commons.talk.busy"));
            }
            if (!TradePerks.serves(player,e.getUUID()) && !Regard.trades(e.talkTown(level).flatMap(t -> t.settlement.person(e.getUUID()))
                    .map(p -> p.relationship(Characters.id(player))).orElse(0))) {
                return Optional.of(Component.translatable("exile_commons.talk.wont_trade"));
            }
            Optional<SettlementData.Town> home = e.talkTown(level);
            Optional<Townsperson> shopkeeper = home.flatMap(t -> t.settlement.person(e.getUUID()));
            if (home.isPresent() && !TownShops.open(level, home.get(), e.getUUID())) {
                return Optional.of(TownShops.shut(level, home.get(), e.getUUID()));   // shop hours, by the town's sun (#2281)
            }
            e.setTradingPlayer(player);
            boolean counter = home.isPresent() && shopkeeper.isPresent() && !e.isBaby()
                    && shopkeeper.get() == LocalMarket.keeper(home.get().settlement)
                    && !closed(level, home.get(), shopkeeper.get());
            if (e.getOffers().isEmpty() && !counter) {
                e.setTradingPlayer(null);
                // Why there is nothing: out of their goods, no beads to buy, no shop room of their own (2026-12-11);
                // a roster shop's keeper says when they expect more (#2281).
                return Optional.of(shopkeeper.map(p -> {
                    net.minecraft.network.chat.MutableComponent why = TownChatter.whyEmpty(home.get(), p, e.getRandom()).copy();
                    TownShops.expects(level, home.get(), p).ifPresent(more -> why.append(" ").append(more));
                    return (Component) why;
                }).orElseGet(() -> Component.translatable("exile_commons.talk.sold_out")));
            }
            // The sign over the door, and a word from the keeper: what they are out of, else their patter (#2281).
            e.openTradingScreen(player, shopkeeper.map(p -> TownShops.sign(level, home.get(), p, e.getDisplayName()))
                    .orElseGet(e::getDisplayName), 1);
            shopkeeper.ifPresent(p -> com.cybersicilian.exile_core.cue.Cue.say(e,
                    TownShops.expects(level, home.get(), p).orElseGet(() -> TownShops.patter(p, e.getRandom()))));
            TownHaggle.met(player, e);   // how their people trade, once (#2280)
            return Optional.empty();
        }
        if (!(keeper instanceof Mob body) || !ResidentBodies.isBody(body) || shunned(player)) return Optional.empty();
        return BodyMerchant.open(level, body, player) ? Optional.empty()
                : Optional.of(Component.translatable("exile_commons.body.shop_closed"));
    }

    /**
     * Sells out every lot the town can't move right now: goods sold must be in its stock (on its shelves, in its stores
     * or in a workshop, {@link TownStock#refresh}). A known physical unit needs a real source even when another chunk
     * is unloaded. A sale from the workshop still works with no shelves in sight. Also, goods bought always find room, on the keeper's shelves, in the stores
     * or in the workshop (2026-12-11; until then a sale had to come out of a stockpile, so a town with its goods on the
     * books sold nothing, #1002). A vanilla trade hands its goods over before {@link #settle} runs and can't be undone, so the
     * townsperson checks this each time the trade screen asks for the offers ({@code getOffers}), which it does just
     * before it fills the result slot; the shop's one-click trade ({@code Shop.trade}) then checks, hands over and
     * settles in the same tick, so storage can't change in between.
     */
    public static void check(ServerLevel level, UUID person, Stall stall) {
        townOf(level, person).ifPresent(town -> check(level, town, stall));
    }

    private static void check(ServerLevel level, SettlementData.Town town, Stall stall) {
        int act = ProfessionWares.townAct(level, town.center);
        stall.lots().forEach((o, lot) -> {
            if (!o.isOutOfStock() && !movable(level, town, lot, act)) o.setToOutOfStock();
        });
        stall.wares().forEach((o, ware) -> {
            if (!o.isOutOfStock() && !available(town, o, ware, act)) o.setToOutOfStock();
        });
    }

    /** Specialty imports have their own daily quota. A renamed or bundled ware still has a local resale price. */
    private static long wareLimit(Settlement s, Commodity c, int units, boolean bought) {
        return TradePrices.bundle(s.market, c, s.target(c), units, bought);
    }

    static boolean available(SettlementData.Town town, MerchantOffer offer, WareLot ware, int act) {
        if (soldToday(town, ware.key()) >= ware.perDay()) return false;
        var s = town.settlement;
        if (ware.bought() && s.market.treasury() < ware.copper()) return false;
        ItemStack stack = ware.bought() ? offer.getItemCostA().itemStack() : offer.getResult();
        if (!ware.bought() && !StockActs.open(stack, act)) return false;
        Commodity c = EconomyData.commodityFor(stack).orElse(null);
        if (c == null) return true;
        long limit = wareLimit(s, c, stack.getCount(), ware.bought());
        return ware.bought() ? ware.copper() <= limit : c.canSupply(s.tier, act) && ware.copper() >= limit;
    }

    private static boolean movable(ServerLevel level, SettlementData.Town town, ShopLots.Lot lot, int act) {
        Commodity c = DailyTick.goods.get(lot.commodity()).orElse(null);
        if (c == null || !TradePrices.covers(town.settlement.market, c, town.settlement.target(c), lot)) return false;
        if (lot.side() == ShopLots.Side.SELLS) {
            if (!c.canSupply(town.settlement.tier, act)) return false;
            double books = town.settlement.market.stock(lot.commodity());
            if (books - TownWants.reserve(town.settlement, c) < lot.units()) return false;
            int needed = town.shelves.required(lot.commodity(), books, lot.units());
            return needed == 0 || TownStock.take(level, town, lot.commodity(), needed, true) == needed;
        }
        return town.settlement.market.treasury() >= lot.copper() && goods(lot.commodity()).isPresent();
    }

    /**
     * The stall {@code open} prices for {@code customer}, put into the offers list already handed out (a trade screen
     * or a Trading Post may hold it), so a customer who walks up grimy is charged as one.
     */
    public static Stall reopen(ServerLevel level, UUID person, @Nullable Stall held, Player customer) {
        Stall fresh = open(level, person, customer);
        if (customer instanceof ServerPlayer sp) TownHaggle.callBack(fresh, sp, person);
        if (held == null) return fresh;
        held.offers().clear();
        held.offers().addAll(fresh.offers());
        return new Stall(held.offers(), fresh.lots(), fresh.wares(), fresh.builtAt());
    }

    /**
     * What townsfolk charge this customer over the market's price: more while grimy (Hygiene, #909), less under a
     * silvertongue draught (Exile Core alchemy, #1029).
     */
    static double markup(@Nullable Player customer) {
        return customer == null ? 1.0 : Hygiene.priceFactor(Grime.grimy(customer)) * SenseVerbs.priceFactor(customer);
    }

    /** Townsfolk turn away a customer who is grimy and sick (Hygiene, #909). */
    public static boolean shunned(Player customer) {
        if (TradePerks.beloved(customer)) return false;
        boolean sick = !ExileBody.data(customer).sicknesses().active().isEmpty();
        return Hygiene.refusesService(Grime.grimy(customer), sick);
    }

    /**
     * A specialist's own shop, Terraria style: the town goods they deal in (from its stock), then their wares, each
     * opened by its progression flag and restocked at dawn, then the rewards of the commissions the town has done for
     * them. {@code price} is this customer's markup with the seller's mood already in it; {@code exact}, their Exact Change.
     */
    private static void specialistShop(ServerLevel level, SettlementData.Town town, Townsperson p, @Nullable Player customer,
                                       Stall stall, double price, boolean exact) {
        ResourceLocation id = ResourceLocation.tryParse(p.specialist);
        ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
        if (def == null) return;
        Settlement s = town.settlement;
        def.goods().forEach(commodity -> offer(stall, s, commodity, ShopLots.Side.SELLS, price, exact));
        List<ResidentDefinition.Ware> wares = def.wares();
        for (int i = 0; i < wares.size(); i++) {
            ResidentDefinition.Ware ware = wares.get(i);
            if (!carries(level, town, ware) || hiddenFor(level, town, p, customer, ware)) continue;
            sellWare(stall, town, Wares.stack(level, ware), p.specialist + "#" + i, ware.perDay(), ware.copper(), price, exact);
        }
        // Rewards of the commissions this town has done for them, one a day (#486).
        for (Map.Entry<ResourceLocation, Commission> e : Commissions.by(id)) {
            Commission c = e.getValue();
            if (!rewards(level, s, e)) continue;
            ItemStack reward = com.cybersicilian.exile_core.gear.Wares.make(BuiltInRegistries.ITEM.get(c.reward()), c.count());
            sellWare(stall, town, reward, "commission:" + e.getKey(), 1, c.copper(), price, exact);
        }
    }

    private static int soldToday(SettlementData.Town town, String key) {
        return town.waresDay == town.settlement.day ? town.waresSold.getOrDefault(key, 0) : 0;
    }

    /** A trade's own stock beyond its product, what the town's act has opened ({@link ProfessionWares}, #549). */
    private static void professionWares(ServerLevel level, SettlementData.Town town, String profession, Stall stall,
                                        double price, boolean exact, int act) {
        for (ProfessionWares.Offered w : ProfessionWares.today(level, town, profession, act)) {
            sellWare(stall, town, w.goods(), w.key(), w.perDay(), w.copper(), price, exact);
        }
        for (ProfessionWares.Wanted w : ProfessionWares.wanted(profession, act)) buyWare(stall, town, w, exact);
    }

    /**
     * Goods the trade buys from the customer, {@code perDay} a day, paid from the town's treasury at the server's price
     * level (no mood or grime markup: as the town's own buy lots, {@code ShopLots.buys}); none while the treasury
     * can't pay.
     */
    private static void buyWare(Stall stall, SettlementData.Town town, ProfessionWares.Wanted w, boolean exact) {
        int left = w.perDay() - soldToday(town, w.key());
        long copper = ShopLots.warePrice(w.copper(), town.settlement.market.level(), 1.0);
        if (left <= 0 || copper > town.settlement.market.treasury()) return;
        long limit = EconomyData.commodityFor(w.goods())
                .map(c -> wareLimit(town.settlement, c, w.goods().getCount(), true)).orElse(Long.MAX_VALUE);
        long value = ShopLots.boundedPayout(copper, limit, exact);
        if (value < 1 || value > town.settlement.market.treasury()) return;
        ShopLots.Coin pay = ShopLots.payout(value);
        MerchantOffer o = new MerchantOffer(new ItemCost(w.goods().getItem(), w.goods().getCount()), Optional.empty(),
                new ItemStack(CommonsRegistries.coin(pay.kind()), pay.count()), 0, left, 0, 0F);
        stall.offers().add(o);
        stall.wares().put(o, new WareLot(w.key(), pay.value(), true, limit, w.perDay()));
    }

    /**
     * Whether a specialist's ware is open to this town: its flag is set, the town's museum prestige has reached the
     * ware's (the Zoologist's later stock, #1178), and it doesn't grow wild here.
     */
    static boolean carries(ServerLevel level, Settlement s, ResidentDefinition.Ware ware) {
        return (ware.after().isEmpty() || SpecialistArrivals.flag(level, ware.after().get()))
                && s.prestige() >= ware.prestige() && !Wares.grownHere(ware, s.biomes);
    }

    /** {@link #carries(ServerLevel, Settlement, ResidentDefinition.Ware)} and the ware's ring, if it names one, is the town's. */
    static boolean carries(ServerLevel level, SettlementData.Town town, ResidentDefinition.Ware ware) {
        return carries(level, town.settlement, ware)
                && Wares.inRing(ware, com.cybersicilian.exile_core.api.ExileServices.ring(level, town.center));
    }

    /** Whether the town has done this commission and its reward is for sale. */
    private static boolean rewards(ServerLevel level, Settlement s, Map.Entry<ResourceLocation, Commission> e) {
        return e.getValue().copper() > 0 && CommissionData.get(level.getServer()).isDone(s.id, e.getKey());
    }

    /** One of a specialist's own goods on offer, {@code perDay} a day under {@code key}, at its base price times {@code price}. */
    static void sellWare(Stall stall, SettlementData.Town town, ItemStack goods, String key, int perDay, long base,
                                 double price, boolean exact) {
        int left = perDay - soldToday(town, key);
        if (goods.isEmpty() || left <= 0) return;
        long nominal = ShopLots.warePrice(base, town.settlement.market.level(), price);
        long limit = EconomyData.commodityFor(goods)
                .map(c -> wareLimit(town.settlement, c, goods.getCount(), false)).orElse(1L);
        long copper = ShopLots.charge(nominal, limit, exact);
        if (copper < limit) return;
        List<ShopLots.Coin> coins = ShopLots.cost(copper);
        Optional<ItemCost> second = coins.size() > 1 ? Optional.of(cost(coins.get(1))) : Optional.empty();
        MerchantOffer o = new MerchantOffer(cost(coins.get(0)), second, goods, 0, left, 0, 0F);
        stall.offers().add(o);
        stall.wares().put(o, new WareLot(key, copper, false, limit, perDay));
    }

    /**
     * A trade went through: the town's stock and treasury move by the lot, the customer is remembered for it, and
     * what the treasury can no longer pay for is sold out for the rest of the visit.
     */
    public static void settle(ServerLevel level, UUID person, Stall stall, MerchantOffer offer, @Nullable Player customer) {
        ShopLots.Lot lot = stall.lots().get(offer);
        WareLot ware = stall.wares().get(offer);
        Optional<SettlementData.Town> town = townOf(level, person);
        if ((lot == null && ware == null) || town.isEmpty()) return;
        Settlement s = town.get().settlement;
        if (ware != null && ware.bought()) {
            s.market.addTreasury(-ware.copper()); // the town pays, so no coins are made
            town.get().rollWares(s.day);
            town.get().waresSold.merge(ware.key(), 1, Integer::sum);
            stockBought(level, town.get(), person, offer);
        } else if (ware != null) {
            s.market.addTreasury(ware.copper()); // the coins go to the town, so none are made
            town.get().rollWares(s.day);
            town.get().waresSold.merge(ware.key(), 1, Integer::sum);
        } else {
            // Goods move with the lot: off the keeper's shelves or out of the stores where they are there, else out of
            // the workshop's books; bought goods onto the shelves, into the stores, else into the workshop (2026-12-11).
            if (lot.side() == ShopLots.Side.SELLS) TownStock.sellFrom(level, town.get(), person, lot.commodity(), lot.units());
            else goods(lot.commodity()).ifPresent(item -> TownStock.buyInto(level, town.get(), person, new ItemStack(item, lot.units())));
            ShopLots.apply(s.market, lot);
            PriceBook.traded(level.getServer(), s, lot.commodity(), lot.units());
        }
        long worth = ware != null ? ware.copper() : lot.copper();
        boolean out = ware != null ? !ware.bought() : lot.side() == ShopLots.Side.SELLS;
        s.person(person).ifPresent(p -> {
            if (out) ShopFronts.sold(s, p, worth);   // their shop grows on what it sells
            // A counter deal is credited once for its whole worth by CounterParty, not per offer within it.
            if (customer != null && !CounterTrade.counting()) credit(p, Characters.id(customer), worth, false);
            SALES.forEach(l -> l.sold(level, town.get(), p, customer));
        });
        if (customer instanceof net.minecraft.server.level.ServerPlayer sp) {
            ExileHints.fire(sp, "exile_commons:trade", ware != null ? ware.key() : lot.commodity());
        }
        stall.lots().forEach((o, l) -> {
            if (l.side() == ShopLots.Side.BUYS && l.copper() > s.market.treasury()) o.setToOutOfStock();
        });
        stall.wares().forEach((o, w) -> {
            if (w.bought() && w.copper() > s.market.treasury()) o.setToOutOfStock();
        });
        check(level, town.get(), stall);
        SettlementData.get(level.getServer()).setDirty();
    }

    /** What the trade bought goes into the town's storage; what doesn't fit is used up in the workshop. */
    private static void stockBought(ServerLevel level, SettlementData.Town town, UUID keeper, MerchantOffer offer) {
        TownStock.buyInto(level, town, keeper, offer.getItemCostA().itemStack().copy());
    }

    /**
     * Trade moves regard by its worth (#2508, {@link Regard#traded}): the person's regard for the customer moves, grown
     * by their warmth like any good deed, and word of it goes round as a trade ({@link Relationship#witness}).
     */
    public static void credit(Townsperson p, UUID who, long copper, boolean donated) {
        credit(p, who, copper, donated, 0);
    }

    private static void credit(Townsperson p, UUID who, long copper, boolean donated, double gift) {
        int delta = Math.max(Relationship.Event.TRADE.delta,
                Regard.traded(copper, donated, java.util.concurrent.ThreadLocalRandom.current().nextDouble()));
        p.relationships.put(who, Regard.move(p.relationship(who), delta, Relationship.warmth.applyAsDouble(who) + gift,
                java.util.concurrent.ThreadLocalRandom.current().nextDouble()));
        Relationship.witness.felt(p, who, Relationship.Event.TRADE);
    }

    /** The townsperson whose trade window {@code player} has open, with their town. */
    static Optional<Map.Entry<SettlementData.Town, Townsperson>> trading(ServerPlayer player) {
        for (TownspersonEntity e : player.serverLevel().getEntitiesOfClass(TownspersonEntity.class,
                player.getBoundingBox().inflate(12), e -> e.getTradingPlayer() == player)) {
            Optional<SettlementData.Town> town = townOf(player.serverLevel(), e.getUUID());
            Optional<Townsperson> p = town.flatMap(t -> t.settlement.person(e.getUUID()));
            if (p.isPresent()) return Optional.of(Map.entry(town.get(), p.get()));
        }
        return Optional.empty();
    }

    /** A townsperson's side of the shop counter: deals and gifts move their regard; gifts go into the town's storage. */
    private static final class CounterParty implements CounterTrade.Party {
        @Override
        public boolean keeps(ServerPlayer p, net.minecraft.world.inventory.MerchantMenu m) {
            return trading(p).isPresent();
        }

        @Override
        public void sold(ServerPlayer p, net.minecraft.world.inventory.MerchantMenu m, long copper) {
            trading(p).ifPresent(e -> {
                credit(e.getValue(), Characters.id(p), copper, false);
                SettlementData.get(p.server).setDirty();
            });
        }

        @Override
        public void given(ServerPlayer p, net.minecraft.world.inventory.MerchantMenu m, ItemStack stack, long worth) {
            trading(p).ifPresent(e -> {
                int before = stack.getCount();
                ItemStack left = TownStock.put(p.serverLevel(), e.getKey(), stack.copy(), false);
                stack.setCount(left.getCount());
                if (left.getCount() < before) {
                    credit(e.getValue(), Characters.id(p), worth * (before - left.getCount()) / before, true,
                            ExileSkills.bonus(p, "gift_giving.liking_gifts"));
                    SettlementData.get(p.server).setDirty();
                }
            });
        }
    }

    /** Whether a town this size trades in a commodity, and there is an item to trade. */
    private static boolean deals(Settlement s, String commodity) {
        return deals(s, commodity, false);
    }

    /** As above; {@code own}, the keeper's own product, which they sell however small the town is. */
    private static boolean deals(Settlement s, String commodity, boolean own) {
        return DailyTick.goods.get(commodity).filter(c -> own || c.minTier().ordinal() <= s.tier.ordinal()).isPresent()
                && goods(commodity).isPresent();
    }

    private static void offer(Stall stall, Settlement s, String commodity, ShopLots.Side side, double markup, boolean exact) {
        offer(stall, s, commodity, side, markup, exact, false);
    }

    private static void offer(Stall stall, Settlement s, String commodity, ShopLots.Side side, double markup, boolean exact,
                              boolean own) {
        if (!deals(s, commodity, own)) return;
        Commodity c = DailyTick.goods.get(commodity).orElseThrow();
        Item item = goods(commodity).orElseThrow();
        int stack = item.getDefaultMaxStackSize();
        Optional<ShopLots.Lot> lot = side == ShopLots.Side.SELLS
                ? ShopLots.sells(s.market, c, s.target(c), stack, markup,
                        TownWants.reserve(s, c), exact)
                : ShopLots.buys(s.market, c, s.target(c), stack, exact);
        if (c.localOrder() && side == ShopLots.Side.BUYS && lot.isEmpty() && s.market.treasury() > 0)
            lot = LocalMarket.bid(s, c, stack, exact);
        lot.ifPresent(l -> {
            MerchantOffer o = offerFor(l, item);
            stall.offers().add(o);
            stall.lots().put(o, l);
        });
    }

    /**
     * A lot as a vanilla offer: goods for coins in up to two stacks, or goods for one stack of coins. Goods sold are
     * made whole ({@code gear.Wares}): a Tinkers tool with real materials, a flask with its brew.
     */
    static MerchantOffer offerFor(ShopLots.Lot lot, Item item) {
        ItemStack goods = com.cybersicilian.exile_core.gear.Wares.make(item, lot.units());
        if (lot.side() == ShopLots.Side.SELLS) {
            List<ShopLots.Coin> coins = ShopLots.cost(lot.copper());
            Optional<ItemCost> second = coins.size() > 1 ? Optional.of(cost(coins.get(1))) : Optional.empty();
            return new MerchantOffer(cost(coins.get(0)), second, goods, 0, lot.uses(), 0, 0F);
        }
        ShopLots.Coin pay = ShopLots.payout(lot.copper());
        return new MerchantOffer(new ItemCost(item, lot.units()), Optional.empty(),
                new ItemStack(CommonsRegistries.coin(pay.kind()), pay.count()), 0, lot.uses(), 0, 0F);
    }

    /** {@code old} at a new price in coins (a haggled deal, #2280): the same goods, the same stock left. */
    static MerchantOffer repriced(MerchantOffer old, long copper) {
        List<ShopLots.Coin> coins = ShopLots.cost(copper, true);
        Optional<ItemCost> second = coins.size() > 1 ? Optional.of(cost(coins.get(1))) : Optional.empty();
        return new MerchantOffer(cost(coins.get(0)), second, old.getResult().copy(), old.getUses(), old.getMaxUses(), 0, 0F);
    }

    private static ItemCost cost(ShopLots.Coin coin) {
        return new ItemCost(CommonsRegistries.coin(coin.kind()), coin.count());
    }

    /** The item a shopkeeper deals in for a commodity: the first live item in its tag. */
    public static Optional<Item> goods(String commodity) {
        return EconomyData.tag(commodity).flatMap(BuiltInRegistries.ITEM::getTag)
                .flatMap(set -> set.stream().filter(item -> !item.is(CutItems.TAG)).findFirst()).map(Holder::value);
    }

    static Optional<SettlementData.Town> townOf(ServerLevel level, UUID person) {
        return SettlementData.get(level.getServer()).resident(person).map(SettlementData.Resident::town);
    }
}
