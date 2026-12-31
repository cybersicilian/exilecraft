package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.economy.Appetite;
import com.cybersicilian.exile.rules.economy.Appetites;
import com.cybersicilian.exile.rules.economy.Households;
import com.cybersicilian.exile.rules.economy.PriceCurve;
import com.cybersicilian.exile.rules.economy.Provisioning;
import com.cybersicilian.exile_commons.town.MoodModifiers;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;

/**
 * What a town's people go through, from who they are (docs/economy.md § Appetites). Everyone goes through each good's
 * {@code daily_use}; the baskets of the traits a person carries (their trade, specialist, species, the town's tier and
 * climate, being a child) add to it or scale it. Added up, that is the town's demand, which sets each good's target
 * stock: a newcomer who wants a good lifts its price at the same stock, and every shop, link, merchant and wage that
 * prices from {@link Settlement#target} follows. Each day the town uses its non-food goods along the demand curve, and
 * what each person got moves their mood.
 *
 * <p>Glue over the pure rules ({@code libs/exile-rules} {@code economy}); no Minecraft types, so it is unit-tested.
 */
public final class TownWants {
    /** Goods everyone's {@code daily_use} counts as a need besides food and staples, until the data says otherwise. */
    public static final Set<String> DEFAULT_NEEDS = Set.of("tools");

    private static volatile Appetites table = Appetites.EMPTY;
    private static volatile Set<String> needs = DEFAULT_NEEDS;
    private static volatile int version;
    private static final List<BiFunction<Settlement, Townsperson, Collection<String>>> TRAITS = new CopyOnWriteArrayList<>();
    private static final Map<Settlement, State> STATE = Collections.synchronizedMap(new WeakHashMap<>());

    static {
        MoodModifiers.register(TownWants::mood);
    }

    /** One person: the baskets' additions to their day and the factor on their everyday use. */
    private record Eater(Appetite extra, double scale) {}

    /** One town's appetites, worked out once for a given day, folk and table, and what its last day of use did. */
    private static final class State {
        int key;
        boolean ready;
        Appetite extra = Appetite.NONE;
        double heads;
        Map<UUID, Eater> each = Map.of();
        Map<UUID, Double> moods = Map.of();
        Map<UUID, Provisioning.Content> content = Map.of();
        Map<UUID, Long> wages = Map.of();
        long spent, alms;
        Provisioning.Day last = new Provisioning.Day(Map.of(), Map.of());
        Map<String, Integer> shortDays = Map.of();
        /** The day {@link #shortDays} counts up to, and the streaks as they stood the day before it. */
        long shortOn = Long.MIN_VALUE;
        Map<String, Integer> shortBefore = Map.of();
    }

    private TownWants() {
    }

    /** The baskets in play (EconomyData sets them on reload). */
    public static Appetites table() {
        return table;
    }

    /** Sets the baskets, and the goods whose everyday use counts as a need besides food and staples. */
    public static void setTable(Appetites next, Set<String> needGoods) {
        table = Objects.requireNonNull(next);
        needs = Set.copyOf(needGoods);
        version++;
    }

    /**
     * Lets another mod tell more about a person ({@code species:<id>}, a faith, a background): the traits it returns
     * pick their baskets too. A trait with no basket costs nothing.
     */
    public static void addTraits(BiFunction<Settlement, Townsperson, Collection<String>> source) {
        TRAITS.add(Objects.requireNonNull(source));
        version++;
    }

    /** The traits a person carries in a town. */
    public static Set<String> traits(Settlement s, Townsperson p) {
        Set<String> t = new TreeSet<>();
        t.add(Appetites.ALL);
        t.add(tier(s));
        if (p.profession != null) t.add("trade:" + p.profession);
        if (p.specialist != null) t.add("specialist:" + p.specialist);
        if (p.isChild(s.day)) t.add("child");
        if (!p.species.isEmpty()) t.add("species:" + p.species); // their species' basket (appetites.json, #2128)
        t.addAll(climate(s.biomes));
        for (String f : s.features) if (f.startsWith("site:")) t.add(f); // the town's site kind (site:cavern, #2663)
        for (var source : TRAITS) t.addAll(source.apply(s, p));
        return t;
    }

    private static String tier(Settlement s) {
        return "tier:" + s.tier.name().toLowerCase(Locale.ROOT);
    }

    /** {@code climate:cold} or {@code climate:hot} from the biome tags round the town centre. */
    static Set<String> climate(Collection<String> biomes) {
        Set<String> out = new TreeSet<>();
        for (String b : biomes) {
            String path = b.substring(b.indexOf(':') + 1);
            if (path.equals("is_cold") || path.equals("is_snowy") || path.equals("is_icy")) out.add("climate:cold");
            if (path.equals("is_hot") || path.equals("is_desert") || path.equals("is_badlands")) out.add("climate:hot");
        }
        return out;
    }

    /** Whether everyday use of a good is a need: food, staples and the listed goods are. */
    static boolean everydayNeed(Commodity c) {
        return c.food() || c.kind() == CommodityKind.STAPLE || needs.contains(c.id());
    }

    /** Units of a good the town goes through in a day at base price; 0 above the town's tier. */
    public static double perDay(Settlement s, Commodity c) {
        if (c.minTier().ordinal() > s.tier.ordinal()) return 0;
        State st = state(s);
        return st.extra.perDay(c.id()) + Math.max(0, c.dailyUse()) * st.heads;
    }

    /** The town's portion of a good: its day's use and whether anyone in town needs it rather than wants it. */
    public static Appetite.Portion portion(Settlement s, Commodity c) {
        Appetite.Portion extra = state(s).extra.get(c.id());
        boolean need = everydayNeed(c) && c.dailyUse() > 0 || extra != null && extra.kind() == Appetite.Kind.NEED;
        return new Appetite.Portion(perDay(s, c), need ? Appetite.Kind.NEED : Appetite.Kind.WANT);
    }

    /** Target stock: {@link PriceCurve#TARGET_DAYS} of the town's use; 0 for a good above the town's tier. */
    public static double target(Settlement s, Commodity c) {
        return PriceCurve.target(perDay(s, c));
    }

    /** Units of a good a shopkeeper won't sell: a day of the town's need of it, nothing of a want. */
    public static double reserve(Settlement s, Commodity c) {
        return Provisioning.reserve(portion(s, c));
    }

    /** What the town's last day of use met, good by good (1 = all it wanted), for boards and talk. */
    public static Provisioning.Day lastDay(Settlement s) {
        return state(s).last;
    }

    /** Days in a row each good has gone short ({@link ShortWord#BELOW}) up to the last day; saved with the town. */
    public static Map<String, Integer> shortDays(Settlement s) {
        return state(s).shortDays;
    }

    /** The day {@link #shortDays} counts up to (the town's day, or the economy database's for a linked town). */
    public static long shortOn(Settlement s) {
        return state(s).shortOn;
    }

    /**
     * Puts back the streaks a town's ledger saved (#2862), so "No fuel in town for N days" goes on counting after a
     * restart. The day before is taken as one shorter for each, so a read of the same day gives the same count again.
     */
    public static void restoreShort(Settlement s, Map<String, Integer> days, long on) {
        State st = state(s);
        Map<String, Integer> before = new TreeMap<>();
        days.forEach((good, n) -> {
            if (n > 1) before.put(good, n - 1);
        });
        st.shortDays = Map.copyOf(days);
        st.shortBefore = Map.copyOf(before);
        st.shortOn = on;
    }

    /**
     * Counts each good's days short in a row from one day's met shares. Read again on the same day (a linked town's
     * figures come down every few seconds) it gives the same count, so a day is counted once.
     */
    private static void streak(State st, long day, Map<String, Double> met) {
        if (day != st.shortOn) {
            st.shortBefore = st.shortDays;
            st.shortOn = day;
        }
        Map<String, Integer> streak = new TreeMap<>();
        met.forEach((good, share) -> {
            if (share < ShortWord.BELOW) streak.put(good, st.shortBefore.getOrDefault(good, 0) + 1);
        });
        st.shortDays = Map.copyOf(streak);
    }

    /** What this person would say their town is short of, from the last day (#2124); empty when nothing they use is. */
    public static java.util.Optional<ShortWord.Line> shortWord(Settlement s, Townsperson p, CommodityRegistry goods) {
        State st = state(s);
        return ShortWord.of(appetite(s, p, goods), st.last, st.shortDays);
    }

    /**
     * What the town ran short of on its last day, worst first (#2279): each good met below {@code below}, with its
     * daily use and today's price. Townsfolk's errands are asked from these ({@code Errand}), so what they ask for is
     * what the town truly lacks. Empty before the town's first day.
     */
    public static List<Errand.Shortage> shortages(Settlement s, CommodityRegistry goods, double below) {
        List<Errand.Shortage> all = new java.util.ArrayList<>();
        lastDay(s).met().forEach((good, met) -> goods.get(good).ifPresent(c -> all.add(
                new Errand.Shortage(good, met, perDay(s, c), s.market.price(c, target(s, c))))));
        return Errand.worst(all, below);
    }

    /** Share of the day's worth of their work a townsperson is paid; the town keeps the rest for its stores. */
    public static final double WAGE_SHARE = 0.5;

    /**
     * Pays the day's wages from the treasury into townsfolk's purses (Ian, 2026-12-03: "each their own"): each adult
     * working their own trade earns {@link #WAGE_SHARE} of what a day of it is worth at today's prices
     * ({@link Settlement#pay}), everyone the same share of it when the treasury runs short. A hired hand is paid by
     * their station. Local processing trades need a personal work record for this day. Physical trades
     * use the district or station's own work record.
     */
    public static long payWages(Settlement s, CommodityRegistry goods, Map<String, com.cybersicilian.exile_commons.town.Profession> professions) {
        Map<UUID, Long> owed = new LinkedHashMap<>();
        for (Townsperson p : s.people) {
            if (p.profession == null || p.isChild(s.day) || p.employed()
                    || com.cybersicilian.exile_commons.town.Absences.away(s, p)) continue;
            var job = professions.get(p.profession);
            if (job == null) continue;
            if (!job.fromLand() && !s.workedToday(p.id) && !Settlement.REAL_WORK.test(s, job.id())) continue;
            owed.put(p.id, Math.round(Math.max(0, s.pay(p, job, goods)) * WAGE_SHARE));
        }
        Map<UUID, Long> paid = Households.wages(owed, s.market.treasury());
        long total = 0;
        for (Townsperson p : s.people) {
            long w = paid.getOrDefault(p.id, 0L);
            p.purse += w;
            total += w;
        }
        s.market.addTreasury(-total);
        state(s).wages = Map.copyOf(paid);
        return total;
    }

    /**
     * The day's use of every non-food good the town wants (food goes by the town's meals): each person buys their
     * portion along the demand curve at today's price, needs first and covered by the town when they can't pay, wants
     * only as far as their purse reaches. Records each person's content for their mood ({@link MoodModifiers}).
     */
    public static Provisioning.Day use(Settlement s, CommodityRegistry goods) {
        State st = state(s);
        Map<UUID, Households.Buyer> buyers = new LinkedHashMap<>();
        Map<UUID, Townsperson> who = new HashMap<>();
        for (Townsperson p : s.people) {
            Eater e = st.each.get(p.id);
            if (e == null) continue;
            buyers.put(p.id, new Households.Buyer(personal(e, goods, s.tier), p.purse));
            who.put(p.id, p);
        }
        Households.Result<UUID> r = Households.day(buyers, new Households.Till() {
            @Override public double stock(String good) {
                return s.market.stock(good);
            }

            @Override public void take(String good, double units) {
                s.market.addStock(good, -units);
            }

            @Override public double ratio(String good) {
                return goods.get(good).map(c -> PriceCurve.multiplier(s.market.stock(good), target(s, c))).orElse(1.0);
            }

            @Override public long price(String good) {
                return goods.get(good).map(c -> s.market.price(c, target(s, c))).orElse(0L);
            }

            @Override public void pay(long copper) {
                s.market.addTreasury(copper);
            }
        }, good -> goods.get(good).filter(c -> !c.food() && c.minTier().ordinal() <= s.tier.ordinal()).isPresent());
        buyers.forEach((id, b) -> who.get(id).purse = b.purse());
        remember(st, r.content());
        streak(st, s.day, r.day().met());
        st.last = r.day();
        st.spent = r.spent();
        st.alms = r.alms();
        return r.day();
    }

    /**
     * The day of a town the economy's database runs (Commons {@code EconomyLink}, docs/economy.md § What runs where):
     * what each person's market hour met there moves their mood here, as {@link #use} does for a town run here, and
     * what its last full day met of each good ({@code met}, 0 to 1) is the town's last day here: its shortage line,
     * errands and the days each good has gone short, counted on the database's {@code day} (#2862). The one economy is
     * the database's; this only reads it back (#2208).
     */
    public static void fromSim(Settlement s, Map<UUID, Provisioning.Content> content, Map<String, Double> met, long day) {
        State st = state(s);
        if (!content.isEmpty()) remember(st, content);
        if (met.isEmpty()) return;   // before the database's first full day: nothing to say yet
        streak(st, day, met);
        st.last = new Provisioning.Day(Map.of(), met);
    }

    private static void remember(State st, Map<UUID, Provisioning.Content> content) {
        Map<UUID, Double> moods = new HashMap<>();
        content.forEach((id, c) -> moods.put(id, Provisioning.mood(c)));
        st.moods = Map.copyOf(moods);
        st.content = Map.copyOf(content);
    }

    /** How well a person's needs and wants were met on the town's last day; null before the first day. */
    public static Provisioning.Content content(Settlement s, Townsperson p) {
        State st = STATE.get(s);
        return st == null ? null : st.content.get(p.id);
    }

    /** Yesterday's wage of a person, in copper. */
    public static long wage(Settlement s, Townsperson p) {
        State st = STATE.get(s);
        return st == null ? 0 : st.wages.getOrDefault(p.id, 0L);
    }

    /** Coin townsfolk spent at the town's stores on its last day, and the needs it covered for those who couldn't pay. */
    public static long[] spentAndAlms(Settlement s) {
        State st = STATE.get(s);
        return st == null ? new long[] {0, 0} : new long[] {st.spent, st.alms};
    }

    /**
     * What one person goes through a day of the goods they buy (non-food, at the town's tier): what the economy's
     * database has them buy at their market hour (docs/economy.md § What runs where). None before the town's first day.
     */
    public static Appetite appetite(Settlement s, Townsperson p, CommodityRegistry goods) {
        State st = STATE.get(s);
        Eater e = st == null ? null : st.each.get(p.id);
        if (e == null) return Appetite.NONE;
        Map<String, Appetite.Portion> mine = new TreeMap<>();
        personal(e, goods, s.tier).forEach((good, portion) -> {
            if (goods.get(good).filter(c -> !c.food() && c.minTier().ordinal() <= s.tier.ordinal()).isPresent()) {
                mine.put(good, portion);
            }
        });
        return new Appetite(mine);
    }

    /** One person's whole day of non-food goods: everyday use at their scale, plus their baskets. */
    private static Appetite personal(Eater e, CommodityRegistry goods, Tier tier) {
        Map<String, Appetite.Portion> mine = new TreeMap<>();
        for (Commodity c : goods.all()) {
            if (c.food() || c.dailyUse() <= 0 || c.minTier().ordinal() > tier.ordinal()) continue;
            mine.put(c.id(), new Appetite.Portion(c.dailyUse() * e.scale(),
                    everydayNeed(c) ? Appetite.Kind.NEED : Appetite.Kind.WANT));
        }
        return new Appetite(mine).plus(e.extra());
    }

    /** A person's mood from what they got of their needs and wants on the town's last day. */
    static double mood(Settlement s, Townsperson p) {
        State st = STATE.get(s);
        return st == null ? 0 : st.moods.getOrDefault(p.id, 0.0);
    }

    private static State state(Settlement s) {
        int key = Objects.hash(version, s.day, s.tier, s.biomes, folkKey(s));
        State st = STATE.computeIfAbsent(s, k -> new State());
        synchronized (st) {
            if (st.ready && st.key == key) return st;
            Map<UUID, Eater> each = new HashMap<>();
            Appetite extra = Appetite.NONE;
            double heads = 0;
            for (Townsperson p : s.people) {
                Set<String> traits = traits(s, p);
                Eater e = new Eater(table.of(traits), table.scale(traits));
                each.put(p.id, e);
                extra = extra.plus(e.extra());
                heads += e.scale();
            }
            if (each.isEmpty()) { // an empty town counts as one newcomer, so its prices still mean something
                Set<String> traits = Set.of(Appetites.ALL, tier(s));
                extra = table.of(traits);
                heads = table.scale(traits);
            }
            st.extra = extra;
            st.heads = heads;
            st.each = Map.copyOf(each);
            st.key = key;
            st.ready = true;
            return st;
        }
    }

    private static int folkKey(Settlement s) {
        int h = s.people.size();
        for (Townsperson p : s.people) {
            h = 31 * h + Objects.hash(p.id, p.profession, p.specialist, p.species, p.isChild(s.day));
            for (var source : TRAITS) h = 31 * h + source.apply(s, p).hashCode();
        }
        return h;
    }
}
