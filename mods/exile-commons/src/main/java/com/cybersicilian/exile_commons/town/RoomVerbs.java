package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.room.RoomCatalog;
import com.cybersicilian.exile_commons.room.RoomCatalog.Does;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * What the town's rooms open for its people (#3198): the verbs each data room names in its {@code unlocks}
 * ({@code room_types.json}), read from {@link RoomCatalog}, never copied into code. A verb is open while the town has
 * at least one such room (its {@link Settlement#rooms} count, so a room also opens what its parents' data names) and,
 * unless it is a place kind ({@link Does#place}), while its {@code who} lives in town: a trade, a specialist (by the
 * path of its id), {@code watch} (anyone standing the watch), {@code hands} (any grown townsperson) or {@code town}.
 *
 * <p>Each kind is one small rule the daily step asks about ({@link Settlement}, {@link Festivals}, the room survey and
 * errands). Kinds that would stack are bounded: a room kind counts once for Community and safety, per-room kinds count
 * at most {@link #MOST_ROOMS} rooms, and the best of several keeping or yield rules wins. No Minecraft types.
 */
public final class RoomVerbs {
    public static final String TOWN = "town", HANDS = "hands", WATCH = "watch";
    /** The most Community rooms' verbs add together, out of 100. */
    public static final double COMMUNITY_CAP = 12;
    /** The most safety rooms' verbs add together, out of 100. */
    public static final double SAFETY_CAP = 15;
    /** Rooms of one kind past this many add no more guards or coin. */
    public static final int MOST_ROOMS = 3;
    /** The least share of its rate a kept good still spoils at. */
    public static final double KEEP_FLOOR = 0.1;

    private RoomVerbs() {}

    /** One verb open in a town: the room kind that opens it, how many of them count (at most {@link #MOST_ROOMS}). */
    public record Open(RoomType room, int rooms, RoomCatalog.Unlock unlock, int offset, int allocated) {
        public Open(RoomType room, int rooms, RoomCatalog.Unlock unlock) { this(room,rooms,unlock,0,0); }
    }

    /** Every verb open in the town today, in room order. */
    public static List<Open> open(Settlement s) {
        List<Open> out = new ArrayList<>();
        for (RoomType t : RoomCatalog.types()) {
            int n = s.rooms.getOrDefault(t, 0);
            if (n <= 0) continue;
            for (RoomCatalog.Unlock u : RoomCatalog.get(t).unlocks()) {
                if (u.does().place() || present(s, u.who())) out.add(new Open(t, Math.min(n, MOST_ROOMS), u));
            }
        }
        return out;
    }

    /** Whether someone the verb names lives in town. */
    public static boolean present(Settlement s, String who) {
        return switch (who) {
            case TOWN -> !s.people.isEmpty();
            case HANDS -> s.people.stream().anyMatch(p -> !p.isChild(s.day));
            case WATCH -> s.people.stream().anyMatch(p -> Duties.watches(p.profession));
            default -> s.people.stream().anyMatch(p -> !p.isChild(s.day)
                    && (who.equals(p.profession) || who.equals(path(p.specialist))));
        };
    }

    /** The two economies consume the same ordered work, including limited trade batches. */
    public static List<Open> production(Settlement s, CommodityRegistry goods) {
        return production(s, goods, s.market, null);
    }

    /** Plan against the same shelves that earlier shifts just used. A forecast owns a private stock snapshot. */
    private static List<Open> production(Settlement s, CommodityRegistry goods, Market stock,
                                         WorkshopDay.Forecast forecast) {
        List<Open> work = open(s);
        work.addAll(WorkshopOrders.plan(s, goods, stock, forecast));
        return work;
    }

    private static String path(String id) {
        return id == null ? null : id.substring(id.indexOf(':') + 1);
    }

    private static List<Open> of(Settlement s, Does does) {
        return open(s).stream().filter(o -> o.unlock().does() == does).toList();
    }

    /** A sum where each room kind counts once (its largest amount), capped. */
    private static double oncePerRoom(Settlement s, Does does, double cap) {
        Map<RoomType, Double> per = new EnumMap<>(RoomType.class);
        for (Open o : of(s, does)) per.merge(o.room(), o.unlock().amount(), Double::max);
        return Math.min(cap, per.values().stream().mapToDouble(Double::doubleValue).sum());
    }

    private static double perRoom(Settlement s, Does does) {
        return of(s, does).stream().mapToDouble(o -> o.unlock().amount() * o.rooms()).sum();
    }

    private static double best(Settlement s, Does does, ToDoubleFunction<Open> score, double none,
                               java.util.function.DoubleBinaryOperator pick) {
        double v = none;
        for (Open o : of(s, does)) v = pick.applyAsDouble(v, score.applyAsDouble(o));
        return v;
    }

    /** What rest, music and worship add to the town's Community need ({@link Does#COMMUNITY}). */
    public static double community(Settlement s) {
        return oncePerRoom(s, Does.COMMUNITY, COMMUNITY_CAP);
    }

    /** What the town's rooms add to its safety ({@link Does#SAFETY}). */
    public static double safety(Settlement s) {
        return oncePerRoom(s, Does.SAFETY, SAFETY_CAP);
    }

    /** What a festival lifts Community by on top of its own lift ({@link Does#FESTIVAL}). */
    public static double festivalLift(Settlement s) {
        return oncePerRoom(s, Does.FESTIVAL, Festivals.LIFT);
    }

    /** Whether a room the town has is somewhere to feast ({@link Does#FEAST}). */
    public static boolean feast(Settlement s) {
        return !of(s, Does.FEAST).isEmpty();
    }

    /** Guards the watch keeps beyond its usual count ({@link Does#GUARDS}). */
    public static int extraGuards(Settlement s) {
        return (int) Math.floor(perRoom(s, Does.GUARDS));
    }

    /** The share of its rate a good spoils at: the best keeping of it, or of every good ({@link Does#KEEP}). */
    public static double spoilFactor(Settlement s, String good) {
        double f = best(s, Does.KEEP, o -> o.unlock().good().equals(good) || o.unlock().good().equals("*")
                ? o.unlock().amount() : 1, 1, Math::min);
        return Math.max(KEEP_FLOOR, f);
    }

    /** How many times its day's work a trade makes here: the best of the rooms that help it ({@link Does#YIELD}). */
    public static double yieldFactor(Settlement s, String trade) {
        if (trade == null) return 1;
        return best(s, Does.YIELD, o -> o.unlock().trade().equals(trade) ? o.unlock().amount() : 1, 1, Math::max);
    }

    /** Whether hands borrow the town's tools, so work never wants for them ({@link Does#TOOLS}). */
    public static boolean lendsTools(Settlement s) {
        return !of(s, Does.TOOLS).isEmpty();
    }

    /** How far errands reach, as a multiple of the usual ({@link Does#ERRANDS}). */
    public static double errandReach(Settlement s) {
        return best(s, Does.ERRANDS, o -> o.unlock().amount(), 1, Math::max);
    }

    /** How much a death shakes the town's safety, as a share of the usual ({@link Does#MOURN}). */
    public static double mournFactor(Settlement s) {
        return Math.max(0, best(s, Does.MOURN, o -> o.unlock().amount(), 1, Math::min));
    }

    /** Whether each bed in a room of this kind houses one ({@link Does#LODGE}); a place kind, so no one need be in town. */
    public static boolean lodges(RoomType type) {
        RoomCatalog.Entry e = type == null ? null : RoomCatalog.get(type);
        return e != null && e.unlocks().stream().anyMatch(u -> u.does() == Does.LODGE);
    }

    /**
     * The rooms' day of work, run in the daily step after the trades' own: each {@link Does#MAKE} turns its trade's
     * spare inputs into its good, {@link Does#COIN} pays the treasury, and {@link Does#TEACH} brings workers up to its
     * level. Returns what was made. A trade the town works in the world ({@link Settlement#REAL_WORK}) makes nothing here.
     */
    public static Map<String, Double> work(Settlement s, CommodityRegistry goods, Map<String, Profession> professions) {
        return work(s, goods, professions, s.market, null);
    }

    static Map<String, Double> work(Settlement s, CommodityRegistry goods, Map<String, Profession> professions,
                                    Market stock, WorkshopDay.Forecast forecast) {
        Map<String, Double> made = new HashMap<>();
        int teach = 0;
        for (Open o : production(s, goods, stock, forecast)) {
            RoomCatalog.Unlock u = o.unlock();
            switch (u.does()) {
                case MAKE -> make(s, goods, o, made, stock, forecast);
                case COIN -> stock.addTreasury(Math.round(u.amount() * o.rooms()));
                case TEACH -> teach = Math.max(teach, (int) u.amount());
                default -> { }
            }
        }
        if (forecast == null && teach > 0) for (Townsperson p : s.people) {
            Profession job = p.profession == null ? null : professions.get(p.profession);
            if (job == null || p.isChild(s.day) || p.level(job.skill()) >= teach) continue;
            p.addXp(job.skill(), Profession.xpForLevel(teach) - p.skillXp.getOrDefault(job.skill(), 0L));
        }
        return made;
    }

    private static void make(Settlement s, CommodityRegistry goods, Open o, Map<String, Double> made,
                             Market stock, WorkshopDay.Forecast forecast) {
        RoomCatalog.Unlock u = o.unlock();
        if (goods.get(u.good()).isEmpty() || Settlement.REAL_WORK.test(s, u.trade())) return;
        int workers = Math.min((int) makeWorkers(s, u.trade()), o.rooms() * Settlement.WORKERS_PER_ROOM);
        double amount = workers * u.amount();
        amount = WorkshopDay.consume(s, goods, stock, u.good(), amount, u.from(), false, forecast);
        if (amount <= 0) return;
        // A room can add a second task for the same people. Count a crew once for that output.
        if (forecast != null) forecast.hands.merge(u.good(), forecast.allocated.getOrDefault(u.good(), workers), Math::max);
        // A completed room task occupies real people even without a seat in
        // their normal workplace. Forecasts must never consume a shift.
        if (forecast == null) crew(s,u.trade()).skip(o.offset()).limit(o.allocated()>0?o.allocated():workers)
                .forEach(p -> s.recordWork(p.id));
        stock.addStock(u.good(), amount);
        made.merge(u.good(), amount, Double::sum);
    }

    /** Workers available for a room's make verb, including those without a normal workplace seat. */
    public static long makeWorkers(Settlement s, String trade) {
        return crew(s,trade).count();
    }

    private static java.util.stream.Stream<Townsperson> crew(Settlement s,String trade) {
        return s.people.stream().filter(p -> trade.equals(p.profession) && !p.isChild(s.day)
                && !p.employed() && !Absences.away(s, p));
    }
}
