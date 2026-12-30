package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.folk.Haggle;
import com.cybersicilian.exile.rules.names.Script;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.LocalMarket;
import com.cybersicilian.exile_commons.economy.trade.RegionalStaples;
import com.cybersicilian.exile_commons.economy.trade.ShopRoster;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_core.tongue.client.TongueScripts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Shops by place (#2281, docs/plans/town-npc-life.md): the game's side of {@link ShopRoster}. A town's roster follows
 * its size, the land round it, its people and its links; each roster shop is kept by one of its townsfolk on top of
 * their trade, and sells out of the town's stock like any shop ({@link TownShop}).
 *
 * <ul>
 *   <li><b>Imports:</b> a good in a shop's line that the town's own land does not give, while a linked town's does,
 *       came down the link. It costs at least its price where it was made times {@link ShopRoster#importFactor}
 *       (dearer the farther), and the stack names its origin ("from Olsyippius").</li>
 *   <li><b>Odd lots:</b> one or two goods outside the shop's line, out of whatever the town holds, changing every
 *       {@link ShopRoster#CURIO_DAYS} days.</li>
 *   <li><b>Stock that moves:</b> every lot is the town's stock, so it moves with production, trade and the seasons;
 *       a line the town is out of is not offered, and the keeper says when they expect more ({@link #expects}).</li>
 *   <li><b>Keepers:</b> a keeper's temper is the one they haggle with ({@link Haggle#temper}); their patter is said
 *       in it ({@link #patter}); they keep shop through their working day and the market hour by the town's own sun
 *       ({@link #open}); the shop's sign is its name with the word in the town's script ({@link #sign}).</li>
 * </ul>
 */
public final class TownShops {
    /** Lines of patter and of "shut" each temper has in the lang file. */
    public static final int PATTER_LINES = 2;

    private static final RegionalStaples LAND = RegionalStaples.defaults();

    /** Include the workshop line in assignments, shop fronts, the readout and the importer exclusion alike. */
    private static Set<String> line(ShopRoster.Kind kind) {
        return DailyTick.goods.workshops().line(kind);
    }

    private TownShops() {}

    /** A good that came down a link: what, from which town, and how far. */
    public record Import(String commodity, SettlementData.Town from, double blocks) {}

    /** What the land round a town gives it (its biome tags, as the day's survey read them). */
    public static RegionalStaples.Staples staples(Settlement s) {
        return LAND.of(new RegionalStaples.Land(s.biomes, Set.of()), DailyTick.goods);
    }

    /** Called once by world founders, never by a visit, a load, or a player charter. */
    public static void provision(ServerLevel level, SettlementData.Town town) {
        Set<String> terrain = new HashSet<>();
        if (level.hasChunkAt(town.center)) {
            level.getBiome(town.center).tags().forEach(tag -> terrain.add(tag.location().toString()));
        }
        var land = LAND.of(new RegionalStaples.Land(terrain, Set.of()), DailyTick.goods);
        LocalMarket.provision(town.settlement, land, DailyTick.goods, id -> TownShop.goods(id).isPresent());
    }

    private static long townSeed(ServerLevel level, SettlementData.Town town) {
        UUID id = town.settlement.id;
        return level.getServer().overworld().getSeed() ^ id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 31);
    }

    private static long peopleSeed(ServerLevel level, SettlementData.Town town) {
        String people = TownTongues.homeTongue(level, town).map(Tongue::id).orElse("");
        return level.getServer().overworld().getSeed() * 31 + people.hashCode();
    }

    /** The town's roster of shops, in the order they are staffed. */
    public static List<ShopRoster.Kind> roster(ServerLevel level, SettlementData.Town town) {
        Settlement s = town.settlement;
        boolean linked = TownLinks.linksOf(SettlementData.get(level.getServer()), s.id).stream().anyMatch(Transport.Link::inRange);
        return ShopRoster.roster(townSeed(level, town), peopleSeed(level, town), s.tier, town.capital, staples(s), linked);
    }

    /**
     * Who keeps each roster shop: grown townsfolk with a trade (no specialists, nobody on a duty), a shop going first
     * to someone whose trade makes a good in its line, else to the next free hand in id order. A shop nobody is free
     * to keep stays shut.
     */
    public static Map<UUID, ShopRoster.Kind> keepers(ServerLevel level, SettlementData.Town town) {
        Settlement s = town.settlement;
        if (s.tier == Tier.HAMLET) return Map.of();
        List<Townsperson> free = new ArrayList<>();
        for (Townsperson p : s.people) {
            if (!p.isSpecialist() && p.profession != null && !Duties.is(p.profession) && !p.isChild(s.day)) free.add(p);
        }
        free.sort(Comparator.comparing(p -> p.id));
        Map<UUID, ShopRoster.Kind> out = new LinkedHashMap<>();
        for (ShopRoster.Kind kind : roster(level, town)) {
            Townsperson keeper = null;
            for (Townsperson p : free) {
                Profession job = DailyTick.professions.get(p.profession);
                if (job != null && job.product() != null && line(kind).contains(job.product())) {
                    keeper = p;
                    break;
                }
            }
            if (keeper == null && !free.isEmpty()) keeper = free.get(0);
            if (keeper == null) break;
            free.remove(keeper);
            out.put(keeper.id, kind);
        }
        return out;
    }

    /** The roster shop a person keeps, if any. */
    public static Optional<ShopRoster.Kind> shopOf(ServerLevel level, SettlementData.Town town, UUID person) {
        return Optional.ofNullable(keepers(level, town).get(person));
    }

    /**
     * What comes into a town down its links: for each good a linked town's land gives and this town's does not, the
     * nearest such town.
     */
    public static List<Import> imports(ServerLevel level, SettlementData.Town town) {
        SettlementData data = SettlementData.get(level.getServer());
        Settlement s = town.settlement;
        List<String> own = staples(s).cheap();
        Map<String, Import> best = new LinkedHashMap<>();
        for (Transport.Link link : TownLinks.linksOf(data, s.id)) {
            if (!link.inRange()) continue;
            SettlementData.Town other = data.town(link.a.equals(s.id) ? link.b : link.a).orElse(null);
            if (other == null) continue;
            for (String good : staples(other.settlement).cheap()) {
                if (own.contains(good)) continue;
                Import known = best.get(good);
                if (known == null || link.length < known.blocks()) best.put(good, new Import(good, other, link.length));
            }
        }
        return List.copyOf(best.values());
    }

    /**
     * Adds a keeper's roster shop to their stall: its line (imports marked and priced as imports), an importer's
     * every other import, then the day's odd lots. Goods their own trade already offers are left to it.
     */
    static void stock(ServerLevel level, SettlementData.Town town, ShopRoster.Kind kind, TownShop.Stall stall, double markup,
                      boolean exact) {
        Settlement s = town.settlement;
        Set<String> offered = new HashSet<>();
        stall.lots().values().forEach(l -> offered.add(l.commodity()));
        Map<String, Import> imports = new LinkedHashMap<>();
        for (Import i : imports(level, town)) imports.put(i.commodity(), i);
        List<String> line = new ArrayList<>(line(kind));
        if (kind == ShopRoster.Kind.IMPORTER) {
            Set<String> carried = new HashSet<>();
            for (ShopRoster.Kind other : roster(level, town)) carried.addAll(line(other));
            for (String good : imports.keySet()) if (!carried.contains(good)) line.add(good);
        }
        for (String good : line) {
            if (offered.add(good)) offer(stall, s, good, imports.get(good), markup, exact);
        }
        for (String good : curios(level, town, kind, offered)) {
            if (offered.add(good)) offer(stall, s, good, null, markup, exact);
        }
    }

    /** The shop's odd lots today: goods outside every line already offered that the town has a lot of to spare. */
    static List<String> curios(ServerLevel level, SettlementData.Town town, ShopRoster.Kind kind, Set<String> offered) {
        Settlement s = town.settlement;
        List<String> pool = new ArrayList<>();
        for (Commodity c : DailyTick.goods.all()) {
            if (c.localOrder() || offered.contains(c.id()) || line(kind).contains(c.id()) || TownShop.goods(c.id()).isEmpty()) continue;
            if (s.market.stock(c.id()) - TownWants.reserve(s, c) >= 1) pool.add(c.id());
        }
        pool.sort(Comparator.naturalOrder());
        int funded=town.finance.shops.expanded(town.finance,kind.id()) && EconomyLink.financeAccess().publishable()?1:0;
        return ShopRoster.curios(pool, townSeed(level, town) * 31 + kind.ordinal(), s.day,
                ShopRoster.curios(s.tier, town.capital)+funded);
    }

    /**
     * The other goods a bigger shop has room for ({@link ShopFronts#extras}): {@code count} kinds the town has to spare
     * and its size deals in, beyond what the shop already offers, each shop's its own and changing as odd lots do.
     */
    static void extras(ServerLevel level, SettlementData.Town town, Townsperson p, TownShop.Stall stall, int count,
                       double markup, boolean exact) {
        if (count <= 0) return;
        Settlement s = town.settlement;
        Set<String> offered = new HashSet<>();
        stall.lots().values().forEach(l -> offered.add(l.commodity()));
        List<String> pool = new ArrayList<>();
        for (Commodity c : DailyTick.goods.all()) {
            if (c.localOrder() || offered.contains(c.id()) || c.minTier().ordinal() > s.tier.ordinal() || TownShop.goods(c.id()).isEmpty()) continue;
            if (s.market.stock(c.id()) - TownWants.reserve(s, c) >= 1) pool.add(c.id());
        }
        pool.sort(Comparator.naturalOrder());
        for (String good : ShopRoster.curios(pool, p.id.hashCode(), s.day, count)) offer(stall, s, good, null, markup, exact);
    }

    private static void offer(TownShop.Stall stall, Settlement s, String good, Import from, double markup, boolean exact) {
        Commodity c = DailyTick.goods.get(good).orElse(null);
        Item item = TownShop.goods(good).orElse(null);
        if (c == null || item == null) return;
        Optional<ShopLots.Lot> lot = ShopLots.sells(s.market, c, s.target(c), item.getDefaultMaxStackSize(), markup,
                TownWants.reserve(s, c), exact);
        if (lot.isEmpty()) return;
        ShopLots.Lot l = lot.get();
        if (from != null) l = ShopLots.atLeast(l, importFloor(from, c, l.units(), markup));
        MerchantOffer o = TownShop.offerFor(l, item);
        if (from != null) label(o.getResult(), from.from().settlement.name);
        stall.offers().add(o);
        stall.lots().put(o, l);
    }

    /** The least an import lot costs: its price where it was made, times what the road adds, times this customer's markup. */
    static long importFloor(Import from, Commodity c, int units, double markup) {
        Settlement source = from.from().settlement;
        long there = source.market.price(c, source.target(c)) * units;
        return (long) Math.ceil(there * ShopRoster.importFactor(from.blocks()) * markup);
    }

    /** Writes an import's origin on the stack's card: "from Olsyippius". */
    static void label(ItemStack stack, String origin) {
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("exile_commons.shop.from", origin)
                .withStyle(st -> st.withColor(ChatFormatting.GRAY).withItalic(false)))));
    }

    /** The town an import stack names, if it is one. */
    public static boolean imported(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore != null && lore.lines().stream().anyMatch(c -> c.getContents()
                instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("exile_commons.shop.from"));
    }

    /**
     * What a keeper says of a line they are out of: the first good of their roster shop that the town can't spare a
     * lot of, and when more is due: tomorrow for what the town makes, the days its road takes for an import.
     */
    public static Optional<Component> expects(ServerLevel level, SettlementData.Town town, Townsperson p) {
        ShopRoster.Kind kind = shopOf(level, town, p.id).orElse(null);
        if (kind == null) return Optional.empty();
        Settlement s = town.settlement;
        Map<String, Import> imports = new LinkedHashMap<>();
        for (Import i : imports(level, town)) imports.put(i.commodity(), i);
        List<String> line = new ArrayList<>(line(kind));
        if (kind == ShopRoster.Kind.IMPORTER) line.addAll(imports.keySet());
        for (String good : line) {
            Commodity c = DailyTick.goods.get(good).orElse(null);
            Item item = c == null ? null : TownShop.goods(good).orElse(null);
            if (item == null || c.localOrder() && !imports.containsKey(good)) continue;
            if (ShopLots.sells(s.market, c, s.target(c), item.getDefaultMaxStackSize(), 1.0, TownWants.reserve(s, c), false).isPresent()) continue;
            Import from = imports.get(good);
            Component what = Component.translatableWithFallback("exile_commons.good." + good, good.replace('_', ' '));
            return Optional.of(from == null ? Component.translatable("exile_commons.shop.expects.tomorrow", what)
                    : Component.translatable("exile_commons.shop.expects.days", what, ShopRoster.daysAway(from.blocks()),
                            from.from().settlement.name));
        }
        return Optional.empty();
    }

    /** Whether a keeper has their shop open now: their working day and the market hour, by the town's own sun. */
    public static boolean open(ServerLevel level, SettlementData.Town town, UUID person) {
        DayPlan.Phase phase = DayPlan.at(TownClock.dayTime(level, town), DayPlan.offset(person));
        return phase == DayPlan.Phase.WORK || phase == DayPlan.Phase.MARKET;
    }

    /** What a keeper says with their shop shut: before they open, or after they have closed for the day. */
    public static Component shut(ServerLevel level, SettlementData.Town town, UUID person) {
        DayPlan.Phase phase = DayPlan.at(TownClock.dayTime(level, town), DayPlan.offset(person));
        return Component.translatable(phase == DayPlan.Phase.EVENING ? "exile_commons.shop.shut.evening" : "exile_commons.shop.shut.early");
    }

    /** A keeper's word as the shop opens, by the temper they haggle with. */
    public static Component patter(Townsperson p, net.minecraft.util.RandomSource random) {
        String temper = Haggle.temper(p.id).name().toLowerCase(Locale.ROOT);
        return Component.translatable("exile_commons.shop.patter." + temper + "." + random.nextInt(PATTER_LINES));
    }

    /**
     * The sign over a keeper's shop, the trade window's title: the roster shop's name, then the word as the town
     * writes it, in its own script where its tongue has one; their own name for anyone who keeps no roster shop.
     */
    public static Component sign(ServerLevel level, SettlementData.Town town, Townsperson p, Component name) {
        ShopRoster.Kind kind = shopOf(level, town, p.id).orElse(null);
        if (kind == null) return name;
        MutableComponent sign = Component.translatable("exile_commons.shop.kind." + kind.id());
        Optional<Tongue> tongue = TownTongues.homeTongue(level, town);
        Optional<Script> script = tongue.flatMap(TongueScripts::of);
        if (tongue.isPresent() && script.isPresent()) {
            StringBuilder word = new StringBuilder();
            for (Tongue.Span span : tongue.get().hear(kind.id().replace('_', ' '), 0, 0)) word.append(span.text());
            sign.append(" ").append(Component.literal(script.get().spell(word.toString()))
                    .withStyle(st -> st.withFont(ResourceLocation.parse(script.get().lineFont()))));
        }
        return sign.append(" · ").append(name);
    }

    /** The readout of {@code /commons shops}: each roster shop, its keeper's trade, its line, imports and odd lots. */
    public static List<Component> readout(ServerLevel level, SettlementData.Town town) {
        Settlement s = town.settlement;
        List<Component> out = new ArrayList<>();
        List<ShopRoster.Kind> roster = roster(level, town);
        out.add(Component.translatable("command.exile_commons.shops.head", s.name, s.tier.name().toLowerCase(Locale.ROOT),
                roster.size(), String.join(", ", staples(s).cheap())));
        Map<ShopRoster.Kind, UUID> kept = new LinkedHashMap<>();
        keepers(level, town).forEach((id, kind) -> kept.put(kind, id));
        Map<String, Import> imports = new LinkedHashMap<>();
        for (Import i : imports(level, town)) imports.put(i.commodity(), i);
        for (ShopRoster.Kind kind : roster) {
            UUID keeper = kept.get(kind);
            String who = keeper == null ? "-" : s.person(keeper).map(p -> p.profession).orElse("-");
            List<String> line = new ArrayList<>();
            for (String good : line(kind)) {
                Import from = imports.get(good);
                line.add(from == null ? good : good + " (" + from.from().settlement.name + ")");
            }
            if (kind == ShopRoster.Kind.IMPORTER) {
                imports.values().forEach(i -> line.add(i.commodity() + " (" + i.from().settlement.name + ")"));
            }
            Set<String> offered = new HashSet<>(line(kind));
            out.add(Component.translatable("command.exile_commons.shops.row", Component.translatable("exile_commons.shop.kind." + kind.id()),
                    who, String.join(", ", line), String.join(", ", curios(level, town, kind, offered))));
        }
        return out;
    }
}
