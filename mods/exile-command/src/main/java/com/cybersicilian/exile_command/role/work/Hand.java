package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.work.goal.GoalPick;
import com.cybersicilian.exile.rules.work.goal.Strikes;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * The one worker loop (#2490 M6, docs/station-work.md § The one worker loop). A townsperson who works, hired or not,
 * runs this, which picks the work in one order: the town's duty first ({@code RoleGoal}: shelter, the alarm), then the
 * district they were hired onto, then the station they were hired at, then their own trade's district, then a station
 * of their own trade (#2467). Only when none is worked does the trade keep its abstract daily figure ({@link RealWork}).
 * The district and station work themselves stay {@link DistrictHand} and {@link StationHand}; this only chooses.
 *
 * <p>Unhired, the choice follows Millénaire's goal engine (#2508) over the {@link WorkGoals} data: of the goals their
 * trade may take, those allowed at this time of day, past their reoccur delay, under the town's stock limits and caps,
 * are tried in order (order step first, then priority with its random part) until one starts; with nothing to work,
 * a leisure goal ({@link Visit}). A lamplighter's goal walks the town's lamps ({@link LampRound}, #2758). Goal hours are the
 * town's own clock ({@code TownClock}). Work interrupts leisure when it turns up, a goal ends when its hours do, and a goal
 * whose walk keeps failing (stuck after a fresh path and a hop) rests a while.
 */
public final class Hand extends Work {
    /** Ticks between looks for work while at leisure (Millénaire rechecks every ten scheduler ticks). */
    static final int LEISURE_RECHECK = 200;
    /** A goal that fails {@link #STRIKES} times in {@link #STRIKE_WINDOW} ticks rests {@link #REST} ticks. */
    static final int STRIKE_WINDOW = 2400, STRIKES = 3;
    static final long REST = 1200;
    /** How far from the town's centre its stock is counted, for the goals' town limits. */
    static final int STOCK_RADIUS = 48;

    private final DistrictHand district;
    private final StationHand station;
    private final Visit visit;
    private final LampRound lamps;
    private final CartRun cart;
    private final BenchCraft bench;
    private Work active;
    @Nullable private WorkGoal current;
    private Task idle = Task.IDLE;
    private int recheck;
    private final Map<String, Long> notBefore = new HashMap<>();
    private final Map<String, Strikes> strikes = new HashMap<>();

    public Hand(PathfinderMob mob) {
        super(mob);
        district = new DistrictHand(mob);
        station = new StationHand(mob);
        visit = new Visit(mob);
        lamps = new LampRound(mob);
        cart = new CartRun(mob);
        bench = new BenchCraft(mob);
        active = station;
    }

    @Override
    public void duty(Alarm.Duty duty) {
        super.duty(duty);
        district.duty(duty);
        station.duty(duty);
        visit.duty(duty);
        lamps.duty(duty);
        cart.duty(duty);
        bench.duty(duty);
    }

    @Override
    public boolean find() {
        ServerLevel level = (ServerLevel) mob.level();
        current = null;
        idle = Task.IDLE;
        boolean districts = ModList.get().isLoaded("exile_commons");
        if (districts) {
            Optional<Districts.District> hired = district.hiredOn(level);
            if (hired.isPresent()) {
                district.use(goalOf(hired.get().kind).orElse(null));
                return pick(district);
            }
        }
        station.use(null);
        if (Roles.station(mob).isPresent() || !districts) return pick(station);
        return tryGoals(level, g -> true);
    }

    /** Let a natural hauler work their trade without accepting a manual role change or an unrelated leisure goal. */
    public boolean findDistrict() {
        current = null;
        idle = Task.IDLE;
        var trade = CommonsRoles.profession(mob);
        return trade.isPresent() && tryGoals((ServerLevel) mob.level(),
                g -> !g.leisure() && g.trades().contains(trade.get()) && g.districtKind().isPresent());
    }

    /** The best goal for a district kind, ungated: a hired hand works the district they were put on. */
    private static Optional<WorkGoal> goalOf(DistrictKind kind) {
        return WorkGoals.all().stream().filter(g -> g.districtKind().equals(Optional.of(kind)) && !g.leisure())
                .max(Comparator.comparingInt(WorkGoal::priority));
    }

    private boolean pick(Work w) {
        active = w;
        boolean found = w.find();
        idle = w.idleTask();
        return found;
    }

    /** Tries the goals {@code which} lets through, best first, and starts the first that can start. */
    private boolean tryGoals(ServerLevel level, Predicate<WorkGoal> which) {
        Optional<String> trade = CommonsRoles.profession(mob);
        java.util.Set<String> off = CommonsRoles.tasksOff(level, mob);    // tasks the town's keeper switched off (the Jobs tab)
        Predicate<WorkGoal> eligible = g -> which.test(g) && g.forTrade(trade) && !stopped(g, trade, off)
                && g.districtKind().map(DistrictHand.CRAFTS::containsKey).orElse(true);
        long now = level.getGameTime();
        var choices = GoalPick.order(WorkGoals.all(), eligible, situation(level));
        for (WorkGoal g : CommonsRoles.plan(level, mob).goals(choices)) {
            if (g.leisure() && idle != Task.IDLE) return false;
            Work w = worker(g);
            active = w;
            if (w.find()) {
                current = g;
                notBefore.put(g.id(), GoalPick.nextStart(g, now));
                recheck = 0;
                return true;
            }
            if (idle == Task.IDLE) idle = w.idleTask();
        }
        return false;
    }

    /**
     * Whether the town's keeper stopped this goal for someone of {@code trade} (docs/townsfolk-jobs.md § Tasks): the
     * goal itself is off, or it is a goal anyone may take that does what a stopped task of their trade does (the same
     * handler at the same place), so stopping "weave cloth" is not undone by the general "work your trade's station".
     */
    static boolean stopped(WorkGoal g, Optional<String> trade, java.util.Set<String> off) {
        if (off.isEmpty()) return false;
        if (off.contains(g.id())) return true;
        if (!g.trades().isEmpty() || trade.isEmpty()) return false;
        for (WorkGoal o : WorkGoals.all()) {
            if (off.contains(o.id()) && o.trades().contains(trade.get()) && o.handler().equals(g.handler()) && o.place().equals(g.place())) return true;
        }
        return false;
    }

    private Work worker(WorkGoal g) {
        if (g.handler().equals(WorkGoal.LAMPS)) {
            lamps.use(g);
            return lamps;
        }
        if (g.handler().equals(WorkGoal.CART)) {
            cart.use(g);
            return cart;
        }
        if (g.handler().equals(WorkGoal.BUILD_CRAFT)) {
            bench.use(g);
            return bench;
        }
        if (g.handler().equals(WorkGoal.VISIT)) {
            visit.use(g);
            return visit;
        }
        if (g.handler().equals(WorkGoal.STATION)) {
            station.use(g);
            return station;
        }
        district.use(g);
        return district;
    }

    private GoalPick.Situation situation(ServerLevel level) {
        long now = level.getGameTime();
        String town = townKey(level, mob);
        AtomicReference<Map<ResourceLocation, Long>> stock = new AtomicReference<>();   // counted once, if a goal has a limit
        return new GoalPick.Situation(CommonsRoles.tickOfDay(level, mob), now, notBefore, key -> count(stock.updateAndGet(
                m -> m != null ? m : CommonsRoles.townCenter(level, mob.blockPosition())
                        .map(c -> stock(level, c, town)).orElse(Map.of())), key),
                id -> GoalClaims.inTown(mob.getUUID(), id, town, now), ThreadLocalRandom.current());
    }

    private record Stock(long tick, Map<ResourceLocation, Long> held) {
    }

    /** Ticks a town's stock is read for all its hands at once. */
    private static final int STOCK_KEEP = 40;
    private static final Map<String, Stock> STOCKS = new HashMap<>();

    /** What the stores round a town's centre hold, counted once for all its hands. */
    private static Map<ResourceLocation, Long> stock(ServerLevel level, net.minecraft.core.BlockPos center, String town) {
        long now = level.getGameTime();
        Stock s = STOCKS.get(town);
        if (s != null && now >= s.tick() && now - s.tick() < STOCK_KEEP) return s.held();
        STOCKS.values().removeIf(o -> now - o.tick() >= STOCK_KEEP || now < o.tick());
        s = new Stock(now, CoreStores.contents(level, center, STOCK_RADIUS));
        STOCKS.put(town, s);
        return s.held();
    }

    /** How many of an item id or {@code #tag} a store listing holds. */
    static long count(Map<ResourceLocation, Long> stock, String key) {
        if (!key.startsWith("#")) return stock.getOrDefault(ResourceLocation.parse(key), 0L);
        var tag = ItemTags.create(ResourceLocation.parse(key.substring(1)));
        long n = 0;
        for (Map.Entry<ResourceLocation, Long> e : stock.entrySet()) {
            if (BuiltInRegistries.ITEM.get(e.getKey()).builtInRegistryHolder().is(tag)) n += e.getValue();
        }
        return n;
    }

    /** A town's key for the goals' caps: its dimension and centre; "none" outside a town. */
    static String townKey(ServerLevel level, PathfinderMob mob) {
        return CommonsRoles.townCenter(level, mob.blockPosition())
                .map(c -> level.dimension().location() + "@" + c.toShortString()).orElse("none");
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        boolean going = active.tick();
        if (going && current != null && !current.hours().allows(CommonsRoles.tickOfDay(level, mob))) going = false;
        if (going && current != null && current.leisure() && ++recheck >= LEISURE_RECHECK) {
            recheck = 0;            // work turned up: leave the leisure for it, as Millénaire's scheduler does
            Work was = active;
            WorkGoal wasGoal = current;
            if (tryGoals(level, g -> !g.leisure())) {
                was.stop();
                return true;
            }
            active = was;
            current = wasGoal;
        }
        if (!going && current != null && active.lost()) {
            long now = level.getGameTime();
            if (strikes.computeIfAbsent(current.id(), k -> new Strikes(STRIKE_WINDOW, STRIKES)).strike(now)) {
                notBefore.put(current.id(), now + REST);
            }
        }
        return going;
    }

    @Override
    public void stop() {
        active.stop();
        current = null;
    }

    @Override
    public int finished() {
        return active == null ? 0 : active.finished();
    }

    @Override
    public void gaveUp() {
        active.gaveUp();
    }

    @Override public boolean onSupplyTrip() { return active != null && active.onSupplyTrip(); }

    @Override
    public Task task() {
        return active.task();
    }

    @Override
    public Task idleTask() {
        return idle;
    }

    /** The goal in hand, for a roster or a look card; empty for hired work. */
    public Optional<WorkGoal> goal() {
        return Optional.ofNullable(current);
    }
}
