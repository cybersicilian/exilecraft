package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.ShiftIssue;
import com.cybersicilian.exile.rules.economy.SeasonYield;
import com.cybersicilian.exile.rules.hunt.Ward;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A settlement's ledger and its daily step. No Minecraft types: the world glue reports rooms, features and
 * threats in, and acts on the report that comes out (spawn a newcomer, walk a migrant away, and so on).
 */
public final class Settlement {
    /** Workers one workplace room holds. */
    public static final int WORKERS_PER_ROOM = 2;
    /** Days of food surplus needed to grow. */
    public static final double GROW_FOOD_DAYS = 2.0;
    /** A migrant leaves at most every this many days. */
    public static final int MIGRATION_EVERY_DAYS = 3;

    private final Set<UUID> workedToday=new HashSet<>();
    public boolean workedToday(UUID person) { return workedToday.contains(person); }

    void recordWork(UUID person) { workedToday.add(person); }

    /** A resident's local production for this day. A reservation, forecast, room bonus or wage is not a delivery.
     * Transient just like workedToday. A save reopened mid-day must wait for another observed shift. */
    public record Output(long day, String trade, String good, double units) {}
    private record Miss(long day, String trade, ShiftIssue issue) {}
    private final Map<UUID, Miss> missed = new HashMap<>();
    void recordMiss(UUID person, String trade, ShiftIssue issue) {
        if (outputToday(person).isEmpty()) missed.put(person, new Miss(day,trade,issue));
    }
    /** A historical constraint at the worker's turn. A later delivery may already have resolved it. */
    public Optional<ShiftIssue> missedToday(UUID person, String trade) {
        var row=missed.get(person);
        return row!=null && row.day()==day && row.trade().equals(trade)
                ? Optional.of(row.issue()) : Optional.empty();
    }

    private final Map<UUID, Output> output = new HashMap<>();

    void recordOutput(UUID person, String trade, String good, double units) {
        if (Double.isFinite(units) && units > 0) {
            missed.remove(person);
            output.put(person, new Output(day, trade, good, units));
        }
    }
    public Optional<Output> outputToday(UUID person) {
        var row = output.get(person);
        return row == null || row.day() != day ? Optional.empty() : Optional.of(row);
    }

    /** Called after the customer paid for an outgoing sale. Never used for purchases by the town. */
    public java.util.function.ObjLongConsumer<UUID> retailReceipt=(keeper,copper)->{};
    /** Death closes a personal counter. Relocation carries the register intact. */
    public java.util.function.Consumer<Townsperson> counterClosed=keeper->{};
    public final UUID id;
    public String name;
    public final Market market;
    private final Roster<Townsperson> roster = new Roster<>();
    public final List<Townsperson> people = roster;
    public final FoundingCrew crew = new FoundingCrew();

    /** Installed by the owner of the world census. Standalone settlements need no index. */
    public void onRosterChange(Runnable invalidate) {
        roster.invalidate = invalidate;
    }
    /** Typed rooms in town, from the room scanner and room-type rules. */
    public final Map<RoomType, Integer> rooms = new EnumMap<>(RoomType.class);
    /** Bedrooms nobody lives in yet. */
    public int freeBedrooms;
    /**
     * Beds nobody sleeps in, in the town's bedrooms (the room ledger's count, docs/houses.md § Whose room). Every
     * settler needs a bed of their own (Ian, 2026-12-11): a newcomer takes one with their bedroom, and a child is born
     * only when one is free ({@link #bear}; Exile Legends checks it before a couple expects).
     */
    public int freeBeds;
    /** Derelict houses and open plots a builder works through to make bedrooms (#469). */
    public final Rebuilding rebuilding = new Rebuilding();
    /** Core trades whose work site stands in town (a composter for the farmer...), reported by the world glue. */
    public final Set<String> workSites = new java.util.TreeSet<>();
    /** Biome tags at the town centre ("minecraft:is_ocean"), reported by the world glue, for townsfolk's likes. */
    public final Set<String> biomes = new HashSet<>();
    /** Building features such as "mill" or "train_station", reported by the world glue. */
    public final Set<String> features = new HashSet<>();
    /**
     * The feature of a town whose site is a hollow underground (docs/cavern-towns.md, #2663): its folk carry the
     * {@code site:cavern} trait (its appetites basket), it lets bunks and takes freed Runehands. Any {@code site:} feature
     * is a trait of the town's folk ({@code TownWants.traits}); {@code cavern:} features say what its site scored.
     */
    public static final String CAVERN = "site:cavern", SKY = "site:sky";
    /**
     * 0 to 100, raised by won raids, lowered by lost ones, crimes, disasters and deaths in town; it settles back toward
     * {@link #SAFETY_BASE} a little each day ({@link #settleSafety}). Guards add on top ({@link #safetyWithGuards}).
     */
    public double safety = SAFETY_BASE;
    /** Where safety rests with nothing happening, and how far it settles back toward it a day (#2937). */
    public static final double SAFETY_BASE = 50, SAFETY_SETTLE = 1;
    /** Safety a townsperson's death on the town's ground takes off (#2937). */
    public static final double SAFETY_PER_DEATH = 3;
    /** Safety each powered guard golem adds, and the most guards can add together. */
    public static final double SAFETY_PER_GUARD = 5, GUARD_SAFETY_CAP = 25;
    /** Powered guard golems in town today (Exile Core automata, guard duty), counted by the world glue each day. */
    public int guards;
    /** Safety each manned guard post adds (#1923), within the guards' cap. */
    public static final double SAFETY_PER_POST = 3;
    /** Guard posts a commander set from a Command Post, and how many have a guard on them, reported by Exile Command. */
    public int posts, postsManned;
    /** A cavern town's lamps, reported by Exile Command ({@code LampDay}, #2758): the lamplighters it keeps. Not saved. */
    public int lamps;
    /** The season where the town stands, set by the world glue each day; null: the even year (docs/seasons.md). */
    public LocalSeason season;
    /** 0 to 100, from a market square, bell, taverns, shrines, festivals. */
    public double community = 50;
    public Tier tier = Tier.HAMLET;
    public long day;
    /** Hunt trophies mounted in town and the species they keep from spawning here (#299). */
    public final Ward ward = new Ward();
    /**
     * Species this town has put on show in a museum (#756). A donation counts once: a second exhibit of a species adds
     * nothing, and taking an exhibit down does not take the donation back.
     */
    public final Set<String> exhibited = new HashSet<>();
    /**
     * Keep levels by good id (#1926): the least stock of a good the town keeps back from trade along its links, set from
     * a Command Post. Trade still sends what it holds above its target when that is more; a good not named keeps its
     * target alone. Saved with the town.
     */
    public final Map<String, Integer> keeps = new java.util.TreeMap<>();
    /** The most a keep level can be: enough to hold every unit a town has, so nothing of the good is sent. */
    public static final int KEEP_ALL = 1_000_000;
    /**
     * What the town's keeper has said about its jobs (docs/townsfolk-jobs.md): posts kept filled, closed trades, pinned
     * people and tasks switched off, set from a Command Post's town page. Saved with the town ({@link TownJobs}).
     */
    public final com.cybersicilian.exile.rules.work.job.JobBook jobs = new com.cybersicilian.exile.rules.work.job.JobBook();

    /** Who lives here, by species, largest share first; newcomers fill it ({@code Folk.next}). Empty until given one. */
    public final List<com.cybersicilian.exile.rules.character.Folk.Share> folk = new ArrayList<>();
    /** The town's regional home tongue id (docs/plans/town-npc-life.md, #2277); empty until picked from locale. */
    public String homeTongue = "";

    public Settlement(UUID id, String name, long treasury) {
        this.id = id;
        this.name = name;
        this.market = new Market(treasury);
    }

    /** Records a museum exhibit of {@code species}; true when it is the town's first, which raises its prestige. */
    public boolean exhibit(String species) {
        return exhibited.add(species);
    }

    /** The town's prestige: one point per species it has exhibited. */
    public int prestige() {
        return exhibited.size();
    }

    public int population() {
        return people.size();
    }

    /**
     * Safety with the guards' share: each powered guard golem adds {@link #SAFETY_PER_GUARD} and each manned guard post
     * {@link #SAFETY_PER_POST}, up to the cap together.
     */
    public double safetyWithGuards() {
        double watch = Math.max(0, guards) * SAFETY_PER_GUARD + Math.max(0, postsManned) * SAFETY_PER_POST;
        return Needs.clamp(safety + Math.min(GUARD_SAFETY_CAP, watch) + RoomVerbs.safety(this));   // armoury, ossuary... (#3198)
    }

    /**
     * Whether the town is fed: its market holds {@link #GROW_FOOD_DAYS} days of food for everyone. Growth asks it, and
     * so do a festival and a stray looking for a home (#1181).
     */
    public boolean fed(CommodityRegistry goods) {
        double foodStock = goods.all().stream().filter(Commodity::food).mapToDouble(c -> market.stock(c.id())).sum();
        return foodStock >= GROW_FOOD_DAYS * Math.max(1, population());
    }

    public double averageMood() {
        return people.stream().mapToDouble(p -> p.needs.mood()).average().orElse(50);
    }

    /** Days of a commodity at the town's current use (infinite when nobody uses it). */
    public double daysOfStock(Commodity c) {
        double use = com.cybersicilian.exile_commons.economy.TownWants.perDay(this, c);
        return use <= 0 ? Double.POSITIVE_INFINITY : market.stock(c.id()) / use;
    }

    /** The keep level of a good ({@link #keeps}): 0 when none is set. */
    public int keep(Commodity c) {
        return keeps.getOrDefault(c.id(), 0);
    }

    /** Sets a good's keep level, within 0 and {@link #KEEP_ALL}; 0 clears it, so trade sends what is above target. */
    public void setKeep(String good, int units) {
        int k = Math.max(0, Math.min(KEEP_ALL, units));
        if (k == 0) keeps.remove(good);
        else keeps.put(good, k);
    }

    /**
     * The stock this town wants of a good: days of what its people go through, by who they are (their trade, kind,
     * climate; docs/economy.md, {@code economy/TownWants}); 0 above the town's tier.
     */
    public double target(Commodity c) {
        return com.cybersicilian.exile_commons.economy.TownWants.target(this, c);
    }

    /**
     * What this town holds above its needs, in copper at base value: its treasury, and its stock over each good's
     * {@link #target}. Only the town's own: never what a player carries, stores or banks (raids read it, #1719).
     */
    public double riches(CommodityRegistry goods) {
        return market.treasury() + goods.all().stream()
                .mapToDouble(c -> Math.max(0, market.stock(c.id()) - target(c)) * c.baseValue()).sum();
    }

    /** Combined price factor for one player trading with one townsperson. */
    public double priceFactor(Townsperson seller, UUID player) {
        return Mood.priceFactor(seller.needs.mood()) * Relationship.priceFactor(seller.relationship(player));
    }

    /** Standing with a player: the average of its people's relationships. */
    public double standing(UUID player) {
        return people.stream().mapToInt(p -> p.relationship(player)).average().orElse(0);
    }

    /** The preserved food, eaten last (the rules' `econ::life::STORES`). */
    public static final String STORES = "stores";

    /**
     * Whether the economy's database runs a town's making, eating, buying and wages (Commons `EconomyLink`). While it
     * does, the database is the town's one economy and this class only acts it out: {@link #spoil}, {@link #produce}
     * and the day's use of goods here are the offline fallback for a server with no link, and take no new rules. A new
     * economy rule goes into the database's {@code econ::} rules first (libs/exile-sim, docs/spacetime.md).
     */
    public static java.util.function.Predicate<Settlement> SIMULATED = s -> false;

    /** How fed the database's last day left the town's people, on average; NaN when it has not said (not saved). */
    public double simFed = Double.NaN;

    /**
     * Whether the database runs the town's day past its market too (#2324, the rules crate's {@code econ::dawn}): its
     * people's five needs settle there and are read back, a grown child takes a bedroom there, and its migrants are
     * picked and moved there, with no body loaded. Here the step then only refreshes what the game owns of a mood (the
     * modifier and the weights), and still decides who arrives. Set by the world's economy link.
     */
    public static java.util.function.Predicate<Settlement> DAY_RUN = s -> false;

    /** The last meal's foods and the share of it that was cooked meals, for the database's food need (not saved). */
    public int mealVariety;
    public double mealShare;

    /**
     * Whether the town works a trade in the world (#2453, docs/plans/districts.md § 9): its district is worked by real
     * hands, whose goods reach the stores as items, so the trade makes no abstract figure. Exile Command answers it;
     * without Command every trade keeps its figure.
     */
    public static java.util.function.BiPredicate<Settlement, String> REAL_WORK = (s, trade) -> false;

    /**
     * Whether the town takes nobody in: no newcomer arrives ({@link #grow}), nobody is settled from outside
     * ({@link #settle}) and its room survey counts no bedroom free, so no migrant or lodger picks it. Exile Legends
     * answers it for a town that fell into a delve (#2328), for a spell after the fall; without Legends no town is shut.
     */
    public static java.util.function.Predicate<Settlement> SHUT = s -> false;

    /** A person's share of a day's work past trade, skill and mood; Legends' elders work at half (#1898). */
    public static java.util.function.ToDoubleBiFunction<Settlement, Townsperson> WORK = (s, p) -> 1;

    /** Everything that happened in one daily step. */
    public record DayReport(Map<String, Double> produced, double fedFraction, int foodVariety,
                            Optional<UUID> newcomer, Optional<UUID> migrant, Tier tier, boolean tierChanged) {
    }

    public DayReport step(CommodityRegistry goods, Map<String, Profession> professions, Supplier<UUID> ids) {
        return step(goods, professions, ids, () -> Optional.empty());
    }

    /**
     * Performs one arrival check as part of the daily ledger step, Terraria style: a specialist whose condition holds
     * comes first, then a founder for a core trade whose work site stands in town; both need only a free bedroom.
     * Anyone else comes only to a fed, content town.
     */
    public DayReport step(CommodityRegistry goods, Map<String, Profession> professions, Supplier<UUID> ids,
                          Supplier<Optional<String>> specialistArrival) {
        return step(goods,professions,ids,specialistArrival,() -> false);
    }

    public DayReport step(CommodityRegistry goods, Map<String, Profession> professions, Supplier<UUID> ids,
                          Supplier<Optional<String>> specialistArrival, java.util.function.BooleanSupplier rations) {
        day++;
        for (var p : people) if (p.grownOn == day) p.skills.prepare(p.skillXp);
        // A town the economy's database runs (docs/economy.md § What runs where) makes, eats, buys and pays there:
        // here it only reads how fed its people are, for their needs, and leaves its stores to the simulation.
        boolean simulated = SIMULATED.test(this);
        workedToday.clear();
        output.clear();
        missed.clear();
        if (!simulated) spoil(goods, market);
        Map<String, Double> produced = simulated ? Map.of() : produce(goods, professions);
        Map<String, Double> stores = simulated ? Map.copyOf(market.stockView()) : Map.of();
        double[] food = eat(goods);
        if (simulated) {
            stores.forEach(market::setStock);
        } else {
            useGoods(goods, professions);
        }
        // Run there, the town's fed share is the database's; the local meal above only gives its variety and meals.
        double fed = simulated && !Double.isNaN(simFed) ? simFed : food[0];
        if (!simulated && fed < 1 && rations.getAsBoolean()) {
            food[1]++;
            food[2] = food[2] * fed + (1 - fed);
            fed = 1;
        }
        boolean dayRun = simulated && DAY_RUN.test(this);
        mealVariety = (int) food[1];
        mealShare = food[2];
        updateNeeds(goods, fed, (int) food[1], food[2], dayRun);
        chooseJobs(goods, professions);
        keepWatch();
        keepLamps();
        drift();
        settleSafety();
        if (!dayRun) comeOfAge();   // the database gives a grown child their room, and the link reads it back
        rebuilding.workDay(this);
        Optional<UUID> newcomer = grow(goods, ids, specialistArrival);
        Optional<UUID> migrant = dayRun ? Optional.empty() : pickMigrant();   // its dawn picks and moves them
        Tier before = tier;
        tier = Tier.of(population(), features);
        newcomer.flatMap(this::person).ifPresent(p -> TownEvents.arrived(this, p));
        DayReport report = new DayReport(produced, fed, (int) food[1], newcomer, migrant, tier, tier != before);
        TownEvents.dayStepped(this, report);
        return report;
    }

    /** The day's spoilage, each food at its rate scaled by the town's season (docs/seasons.md § N2). */
    double spoilShare(Commodity c) {
        return c.spoil() <= 0 ? 0
                : Math.min(1, c.spoil() * SeasonYield.spoilScale(season) * RoomVerbs.spoilFactor(this, c.id()));
    }

    void spoil(CommodityRegistry goods, Market stock) {
        for (Commodity c : goods.all()) {
            double share = spoilShare(c);
            if (share > 0) stock.addStock(c.id(), -stock.stock(c.id()) * share);
        }
    }

    /** Days of their trade's work a townsperson brings with them when they join a town from the world. */
    public static final double STOCK_IN_TRADE_DAYS = 4;

    /**
     * A worker who joins the books from the world (a villager becoming a townsperson, a settler) brings their stock in
     * trade: {@link #STOCK_IN_TRADE_DAYS} days of their product, so their shop has goods on its first day rather than
     * after their first full day's work (2026-12-11, "NPCs never have shops with stock").
     */
    public void bringStockInTrade(Townsperson p, CommodityRegistry goods, Map<String, Profession> professions) {
        Profession job = p.profession == null ? null : professions.get(p.profession);
        if (job == null || goods.get(job.product()).isEmpty()) return;
        goods.workshops().arrive(market, goods, job, Math.ceil(job.output() * STOCK_IN_TRADE_DAYS));
    }

    /** The yield of a good from the land here this month. */
    public double yieldOf(CommodityRegistry goods, String good) {
        return goods.get(good).map(c -> SeasonYield.factor(c.seasonYield(), season)).orElse(1.0);
    }

    /**
     * What a trade makes here this month and at what yield: a trade from the land makes its good at the month's
     * yield, or its off-season product when that yield is too low; a craft follows its inputs (docs/seasons.md § N1).
     */
    public Map.Entry<String, Double> today(CommodityRegistry goods, Profession job) {
        if (!job.fromLand()) return Map.entry(job.product(), 1.0);
        double own = yieldOf(goods, job.product());
        if (job.offSeason() != null && SeasonYield.offSeason(own) && goods.get(job.offSeason()).isPresent()) {
            return Map.entry(job.offSeason(), yieldOf(goods, job.offSeason()));
        }
        return Map.entry(job.product(), own);
    }

    private Map<String, Double> produce(CommodityRegistry goods, Map<String, Profession> professions) {
        return WorkshopDay.run(this, goods, professions, market, null);
    }

    /** Returns {fed fraction, distinct foods eaten, share of meals}. */
    private double[] eat(CommodityRegistry goods) {
        int need = population();
        if (need == 0) {
            return new double[] {1, 0, 0};
        }
        double left = need;
        double meals = 0;
        int variety = 0;
        Optional<Commodity> cooked = goods.get("meals");
        if (cooked.isPresent()) {
            meals = Math.min(left, market.stock("meals"));
            market.addStock("meals", -meals);
            left -= meals;
            if (meals > 0) {
                variety++;
            }
        }
        // Fresh food shared out, then the preserved stores, kept for when the fresh runs out (docs/seasons.md § N2).
        List<Commodity> raw = goods.all().stream().filter(c -> c.food() && !c.id().equals("meals")
                && !c.id().equals(STORES)).toList();
        double rawStock = raw.stream().mapToDouble(c -> market.stock(c.id())).sum();
        if (left > 0 && rawStock > 0) {
            double take = Math.min(left, rawStock);
            for (Commodity c : raw) {
                double s = market.stock(c.id());
                if (s <= 0) {
                    continue;
                }
                market.addStock(c.id(), -take * s / rawStock);
                variety++;
            }
            left -= take;
        }
        double kept = Math.min(left, market.stock(STORES));
        if (kept > 0) {
            market.addStock(STORES, -kept);
            left -= kept;
            variety++;
        }
        return new double[] {(need - left) / need, variety, meals / need};
    }

    /**
     * Wages into townsfolk's purses, then the day's use of non-food goods, bought along each one's demand curve at
     * today's price, needs first (docs/economy.md).
     */
    private void useGoods(CommodityRegistry goods, Map<String, Profession> professions) {
        com.cybersicilian.exile_commons.economy.TownWants.payWages(this, goods, professions);
        com.cybersicilian.exile_commons.economy.TownWants.use(this, goods);
    }

    private void updateNeeds(CommodityRegistry goods, double fed, int variety, double mealShare, boolean dayRun) {
        double foodScore = foodScore(fed, variety, mealShare);
        double toolsDays = goods.get("tools").map(this::daysOfStock).orElse(Double.POSITIVE_INFINITY);
        boolean lent = RoomVerbs.lendsTools(this);   // a tool shed lends its rack's tools (#3198)
        double community = Needs.clamp(this.community + RoomVerbs.community(this));   // rest, music, worship (#3198)
        for (Townsperson p : people) {
            p.foodVariety = variety;
            p.needs.modifier = MoodModifiers.total(this, p);
            p.needs.weights = Needs.weightsOf.apply(p.specialist);
            if (dayRun) continue;   // the five needs settle in the database (#2324)
            double home = p.housed ? Needs.clamp(p.homeValue) : 0;
            double work = p.isChild(day) ? 80 // children play; no job is no hardship yet
                    : p.isSpecialist() || p.profession != null ? (toolsDays >= 1 || lent ? 80 : 50) : 20;
            p.needs.food = smooth(p.needs.food, foodScore);
            p.needs.home = smooth(p.needs.home, home);
            p.needs.work = smooth(p.needs.work, work);
            p.needs.safety = smooth(p.needs.safety, safetyWithGuards());
            p.needs.community = smooth(p.needs.community, community);
        }
    }

    /**
     * The food need's score for a day: how fed, how varied (up to four foods), how much of it was cooked meals. The
     * rules crate's {@code econ::town::food_score} is its twin (#2324); both read {@code economy/town.txt}.
     */
    public static double foodScore(double fed, int variety, double mealShare) {
        return fed * 60 + Math.min(variety, 4) / 4.0 * 25 + mealShare * 15;
    }

    /** A day's need settles halfway from yesterday's toward today's score (twin: {@code econ::town::smooth}). */
    public static double smooth(double old, double now) {
        return Needs.clamp(old * 0.5 + now * 0.5);
    }

    /** Pay for a person in a job: the value of a day's output (this month's, from the land) minus the inputs it eats. */
    public double pay(Townsperson p, Profession job, CommodityRegistry goods) {
        Map.Entry<String, Double> work = today(goods, job);
        Optional<Commodity> product = goods.get(work.getKey());
        if (product.isEmpty()) {
            return 0;
        }
        double inputs = 0;
        for (Map.Entry<String, Double> in : job.inputs().entrySet()) {
            inputs += goods.get(in.getKey()).map(c -> (double) market.price(c, target(c))).orElse(0.0) * in.getValue();
        }
        return Wages.dayValue(job.output() * work.getValue(), Profession.levelFactor(p.level(job.skill())),
                market.price(product.get(), target(product.get())), inputs);
    }

    /**
     * A station worker's daily wage in copper: a day of their trade at their level at this market ({@link #pay}),
     * at least one copper, so someone with no trade still costs something.
     */
    public long wage(Townsperson p, Map<String, Profession> professions, CommodityRegistry goods) {
        Profession job = p.profession == null ? null : professions.get(p.profession);
        return Wages.daily(job == null ? 0 : pay(p, job, goods));
    }

    /** Hires a townsperson to work a station from a Command Post, from {@code day}. */
    public void hire(Townsperson p, long station, String dimension, UUID employer, long day) {
        // WORK can be repeated from a command post or a crew panel. The worker sells one shift per day.
        Employment prior = p.employment;
        Wages.Account account = Wages.Account.hired(day);
        if (prior != null && prior.employer.equals(employer)) {
            account = prior.account; // Moving stations also preserves an unpaid streak.
        } else {
            long paid = prior == null ? p.stationPaidThrough : prior.account.paidDay();
            if (paid >= day) account = new Wages.Account(paid, day - 1, 0);
        }
        p.stationPaidThrough = Long.MIN_VALUE;
        p.employment = new Employment(station, dimension, employer, account);
    }

    /** Lets a hired hand go: they are back in the job market from the next day. */
    public void release(Townsperson p) {
        if (p.employment == null) return;
        p.stationPaidThrough = p.employment.account.paidDay();
        p.employment = null;
    }

    /** Free places by work room: each room of a kind holds {@link #WORKERS_PER_ROOM}, less those who work in one now. */
    public Map<RoomType, Integer> places(Map<String, Profession> professions) {
        Map<RoomType, Integer> free = new EnumMap<>(RoomType.class);
        rooms.forEach((type, n) -> free.put(type, n * WORKERS_PER_ROOM));
        for (Townsperson p : people) {
            if (p.profession != null && professions.containsKey(p.profession)) {
                free.merge(professions.get(p.profession).workRoom(), -1, Integer::sum);
            }
        }
        return free;
    }

    /**
     * Staffs the town to its job book now, not at the next day's step: called when its keeper changes the book at a
     * Command Post, so a post set or a person pinned is seen at once.
     */
    public void restaff(Map<String, Profession> professions) {
        staff(professions, places(professions));
    }

    private void chooseJobs(CommodityRegistry goods, Map<String, Profession> professions) {
        Map<RoomType, Integer> free = places(professions);
        staff(professions, free);
        Map<String, Integer> inTrade = new HashMap<>();
        for (Townsperson p : people) if (p.profession != null) inTrade.merge(p.profession, 1, Integer::sum);
        for (Townsperson p : people) {
            // Explicit posts and pins took precedence in staff(). Keep idle volunteers for a live founding crew.
            if (!onMarket(p) || (p.profession == null && crew.holds(p.id))) {
                continue;
            }
            // The keeper's book bounds the market: a pinned person stays, and a trade spares nobody below its posts.
            if (com.cybersicilian.exile.rules.work.job.Staffing.held(jobs, p.id, p.profession,
                    p.profession == null ? 0 : inTrade.getOrDefault(p.profession, 0))) {
                continue;
            }
            Profession current = p.profession == null ? null : professions.get(p.profession);
            double currentPay = current == null ? 0 : pay(p, current, goods);
            Profession best = null;
            double bestPay = currentPay;
            for (Profession job : professions.values()) {
                if (job == current || jobs.closed(job.id()) || free.getOrDefault(job.workRoom(), 0) <= 0) {
                    continue;
                }
                double pay = pay(p, job, goods);
                // Switch only for a clearly better job, so people don't flicker between two.
                if (pay > bestPay * 1.2 + 0.5) {
                    best = job;
                    bestPay = pay;
                }
            }
            if (best != null) {
                if (current != null) {
                    free.merge(current.workRoom(), 1, Integer::sum);
                }
                if (p.profession != null) inTrade.merge(p.profession, -1, Integer::sum);
                free.merge(best.workRoom(), -1, Integer::sum);
                p.profession = best.id();
                inTrade.merge(best.id(), 1, Integer::sum);
            }
        }
    }

    /** Whether the job market (and the keeper's job book) may move this person: not a founder or specialist, a hired hand, someone on a duty or a child. */
    private boolean onMarket(Townsperson p) {
        return p.post == null && !Absences.away(this, p) && !(p.keepsRole() || p.employed() || Duties.is(p.profession) || p.isChild(day));
    }

    /**
     * Staffs the town to its job book before the market runs ({@link com.cybersicilian.exile.rules.work.job.Staffing}):
     * pins, closed trades, then posts. {@code free} is the market's count of free places by work room, kept in step.
     */
    private void staff(Map<String, Profession> professions, Map<RoomType, Integer> free) {
        if (jobs.isEmpty()) return;
        Set<UUID> living = new HashSet<>();
        for (Townsperson p : people) living.add(p.id);
        jobs.prune(living);
        if (crew.active()) releaseAutomaticDuties(crew.reserved(this));
        List<com.cybersicilian.exile.rules.work.job.Staffing.Worker> workers = new ArrayList<>();
        for (Townsperson p : people) {
            workers.add(new com.cybersicilian.exile.rules.work.job.Staffing.Worker(p.id, p.profession, onMarket(p),
                    trade -> Optional.ofNullable(professions.get(trade)).map(j -> p.level(j.skill())).orElse(1)));
        }
        Map<String, Integer> places = new HashMap<>();
        free.forEach((room, n) -> places.put(room.id(), n));
        var changes = com.cybersicilian.exile.rules.work.job.Staffing.plan(workers, jobs,
                trade -> Optional.ofNullable(professions.get(trade)).map(j -> j.workRoom().id()).orElse(null), places);
        changes.forEach((id, trade) -> person(id).ifPresent(p -> p.profession = trade.orElse(null)));
        for (RoomType room : RoomType.values()) if (places.containsKey(room.id())) free.put(room, places.get(room.id()));
    }

    /**
     * Feelings fade a point a day ({@link Relationship.Event#DAILY_DRIFT}) back toward the first impression (neutral,
     * or a prejudice), except where a bond keeps them; a feeling back at its first impression is forgotten. A prejudice
     * that was won over (regard brought up to {@link Relationship.Level#WARY}) fades only to wary, and is kept there.
     */
    public void drift() {
        for (Townsperson p : people) {
            var it = p.relationships.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                if (Relationship.bond.keeps(p.id, e.getKey())) continue;
                int first = Relationship.firstImpression.of(p, e.getKey());
                // A prejudice below the trade floor, once won over, fades only to the floor and is kept there: won over
                // stays won over (an Illager's "won't serve you until you win them over"), not refused a day later.
                boolean wonOver = first < Relationship.Level.WARY.from && e.getValue() >= Relationship.Level.WARY.from;
                int base = wonOver ? Relationship.Level.WARY.from : first;
                int v = base + Relationship.apply(e.getValue() - base, Relationship.Event.DAILY_DRIFT);
                if (v == first) it.remove();
                else e.setValue(v);
            }
        }
    }

    /**
     * Safety settles {@link #SAFETY_SETTLE} a day back toward {@link #SAFETY_BASE}, as feelings fade ({@link #drift}):
     * a lost raid's fear and a won one's confidence both wear off in about two weeks (#2937).
     */
    public void settleSafety() {
        safety = settled(safety);
    }

    /** A safety figure after a day's settling toward {@link #SAFETY_BASE} (twin: {@code econ::town::settle_safety}). */
    public static double settled(double safety) {
        return safety > SAFETY_BASE ? Math.max(SAFETY_BASE, safety - SAFETY_SETTLE) : Math.min(SAFETY_BASE, safety + SAFETY_SETTLE);
    }

    /** A townsperson died on the town's ground: the town feels less safe ({@link #SAFETY_PER_DEATH}, #2937). */
    public void mourn() {
        safety = Math.max(0, safety - SAFETY_PER_DEATH * RoomVerbs.mournFactor(this));   // a wake at the mortuary (#3198)
    }

    /** The watch the town would like. The actual watch may be smaller if the crew has no one to spare. */
    public int watchTarget() {
        int wanted = Duties.guardsWanted(population(), rooms.getOrDefault(RoomType.GUARDHOUSE, 0), posts);
        return Math.max(wanted, Math.min(wanted + RoomVerbs.extraGuards(this), population() / 2));
    }

    public void keepWatch() {
        keepDuty(Duties.GUARD, watchTarget());
    }

    private void releaseAutomaticDuties(Set<UUID> reserved) {
        if (reserved.isEmpty()) return;
        for (var p : people) if (reserved.contains(p.id)
                && (Duties.GUARD.equals(p.profession) || Duties.LAMPLIGHTER.equals(p.profession))) p.profession = null;
    }

    /** Keeps {@link Duties#lamplightersWanted} lamplighters for the town's {@link #lamps} (#2758), as the watch is kept. */
    public void keepLamps() {
        keepDuty(Duties.LAMPLIGHTER, Duties.lamplightersWanted(lamps, population()));
    }

    /**
     * Keeps {@code wanted} people on a duty: drafts the jobless first, then the lowest-skilled workers (never anyone on
     * another duty); stands the newest down when there are too many.
     */
    private void keepDuty(String duty, int wanted) {
        var reserved = crew.reserved(this);
        releaseAutomaticDuties(reserved);
        List<Townsperson> on = people.stream().filter(p -> duty.equals(p.profession)).toList();
        int have = on.size();
        for (int i = on.size() - 1; i >= 0 && have > wanted; i--, have--) on.get(i).profession = null;
        if (have >= wanted) return;
        List<Townsperson> pool = people.stream().filter(p -> !reserved.contains(p.id)
                && !p.keepsRole() && !p.employed() && !Duties.is(p.profession) && !p.isChild(day))
                .sorted(Comparator.comparing((Townsperson p) -> p.profession != null)
                        .thenComparingLong(p -> p.skillXp.values().stream().mapToLong(Long::longValue).sum()))
                .toList();
        for (Townsperson p : pool) {
            if (have >= wanted) break;
            p.profession = duty;
            have++;
        }
    }

    private Optional<UUID> grow(CommodityRegistry goods, Supplier<UUID> ids, Supplier<Optional<String>> specialistArrival) {
        if (freeBedrooms <= 0 || SHUT.test(this)) {
            return Optional.empty();
        }
        Optional<String> specialist = specialistArrival.get();
        if (specialist.isPresent()) {
            return arrive(new Townsperson(ids.get(), specialist.get()));
        }
        Optional<String> trade = openTrade();
        if (trade.isPresent()) {
            Townsperson founder = new Townsperson(ids.get(), null);
            founder.profession = trade.get();
            founder.founder = true;
            return arrive(founder);
        }
        if (averageMood() < Mood.GROW_AT_LEAST) {
            return Optional.empty();
        }
        if (!fed(goods)) {
            return Optional.empty();
        }
        return arrive(new Townsperson(ids.get(), null));
    }

    /** The first core trade (by id) whose work site stands in town and that nobody here works yet. */
    public Optional<String> openTrade() {
        return workSites.stream().filter(t -> people.stream().noneMatch(p -> t.equals(p.profession))).findFirst();
    }

    /**
     * Moves someone in from outside the daily step (a rescued specialist sent here from the Wake Hall's lodge,
     * {@code Lodgings}): they take a free bedroom like any newcomer. False, and nobody moves, when none is free.
     */
    public boolean settle(Townsperson newcomer) {
        if (freeBedrooms <= 0 || SHUT.test(this)) return false;
        arrive(newcomer);
        TownEvents.arrived(this, newcomer);
        return true;
    }

    private Optional<UUID> arrive(Townsperson newcomer) {
        if (!newcomer.isChild(day)) newcomer.skills.prepare(newcomer.skillXp);
        newcomer.spawnPending = true;
        people.add(newcomer);
        freeBedrooms--;
        freeBeds = Math.max(0, freeBeds - 1);
        return Optional.of(newcomer.id);
    }

    /**
     * A child born here: shares a parent's room, in a bed of their own, until {@code grownOn}, then needs a room of
     * their own. No bedroom is taken, but a free bed is ({@link #freeBeds}); whoever decides a birth (Exile Legends'
     * households) has checked the town has one.
     */
    public Townsperson bear(UUID id, long grownOn) {
        freeBeds = Math.max(0, freeBeds - 1);   // the cradle: one of the town's free beds
        Townsperson child = new Townsperson(id, null);
        child.grownOn = grownOn;
        child.ownsBedroom = false;
        child.spawnPending = true;
        people.add(child);
        return child;
    }

    /** Grown children take a free bedroom when there is one; the rest live at home until one frees or they move out. */
    private void comeOfAge() {
        for (Townsperson p : people) {
            if (p.livesAtHome(day) && freeBedrooms > 0) {
                p.ownsBedroom = true;
                freeBedrooms--;
            }
        }
    }

    private Optional<UUID> pickMigrant() {
        Optional<UUID> leavingHome = people.stream().filter(p -> p.livesAtHome(day)).map(p -> p.id).findFirst();
        if (leavingHome.isPresent()) {
            return leavingHome; // grown, and no room of their own here: they go to find one
        }
        if (day % MIGRATION_EVERY_DAYS != 0) {
            return Optional.empty();
        }
        return people.stream()
                .filter(p -> !p.keepsRole() && !p.isChild(day) && p.needs.mood() < Mood.LEAVE_BELOW)
                .min(Comparator.comparingDouble(p -> p.needs.mood()))
                .filter(p -> !Migration.clock.answers(this, p))
                .map(p -> p.id);
    }

    public Optional<Townsperson> person(UUID id) {
        return people.stream().filter(p -> p.id.equals(id)).findFirst();
    }

    /** Removes a person (they left or died); their bedroom frees up. */
    public Optional<Townsperson> remove(UUID id) {
        Optional<Townsperson> p = person(id);
        p.ifPresent(t -> {
            people.remove(t);
            if (t.housed && t.ownsBedroom) {
                freeBedrooms++;
            }
            if (t.housed && t.post == null) freeBeds++;   // their bed comes free
        });
        return p;
    }
}
