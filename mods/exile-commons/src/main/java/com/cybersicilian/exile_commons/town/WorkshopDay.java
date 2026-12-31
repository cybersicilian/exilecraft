package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.ShiftIssue;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * One pass in roster order, including the room recipes that run after the workers. The day spends real stock
 * and trains workers. A forecast spends a private copy, recording unfilled orders without granting XP or
 * touching the town. It assumes the current roster, season and room survey persist through the next shift.
 */
final class WorkshopDay {
    private WorkshopDay() {}

    static final class Forecast {
        final Map<String, Double> inputs = new HashMap<>();
        final Map<String, Integer> hands = new HashMap<>();
        final Map<String, Integer> allocated = new HashMap<>();
        final Map<String, String> busy = new HashMap<>();
        final Map<RoomType, Integer> seats = new EnumMap<>(RoomType.class);
        final Map<String, String> missingRoom = new HashMap<>();
        final Map<String, String> physical = new HashMap<>();
        final Map<String, String> bottleneck = new HashMap<>();
        final Map<String, Double> shortfall = new HashMap<>();
        final Map<String, Double> reserved = new HashMap<>();

        // Competing batches are alternatives for one shift. Show the next piece each could make,
        // without summing hypothetical bills as consumption or taking tomorrow's food reserve.
        void waiting(String product, String good, double gap) {
            if (gap <= 1e-6) return;
            shortfall.merge(good, gap, Math::max);
            bottleneck.merge(product, good, (a, b) -> a.compareTo(b) < 0 ? a : b);
        }

        // One input can hold up several workers. Count what earlier workers wanted but could not
        // use as well as what they took. Only credit output actually available at this point in the shift.
        void input(String product, String good, double wanted, double spare, double taken) {
            inputs.merge(good, wanted, Double::sum);
            double gap = wanted + reserved.getOrDefault(good, 0.0) - spare;
            if (gap > 1e-6) {
                shortfall.merge(good, gap, Math::max);
                // An independent material can be reserved for an earlier blocked craft. Flag only
                // ingredients that actually throttle this recipe, in stable order.
                if (wanted - spare > 1e-6) bottleneck.merge(product, good,
                        (a, b) -> a.compareTo(b) < 0 ? a : b);
            }
            reserved.merge(good, wanted - taken, Double::sum);
        }
    }

    static Map<String, Double> run(Settlement s, CommodityRegistry goods, Map<String, Profession> jobs,
                                   Market stock, Forecast forecast) {
        Map<String, Double> made = new HashMap<>();
        Map<RoomType, Integer> seats = forecast == null ? new EnumMap<>(RoomType.class) : forecast.seats;
        for (Townsperson person : s.people) {
            if (person.profession == null || person.isChild(s.day) || person.employed() || Absences.away(s, person)) continue;
            Profession job = jobs.get(person.profession);
            if (job == null) continue;
            if (Settlement.REAL_WORK.test(s, person.profession)) {
                if (forecast != null) forecast.physical.putIfAbsent(s.today(goods, job).getKey(), job.id());
                continue;
            }
            int used = seats.merge(job.workRoom(), 1, Integer::sum);
            if (used > s.rooms.getOrDefault(job.workRoom(), 0) * Settlement.WORKERS_PER_ROOM) {
                if (forecast != null) forecast.missingRoom.putIfAbsent(s.today(goods, job).getKey(), job.workRoom().id());
                else s.recordMiss(person.id,job.id(),new ShiftIssue(ShiftIssue.Kind.NO_SEAT,job.workRoom().id()));
                continue;
            }
            var work = s.today(goods, job);
            // A staffed shift with no yield records zero. An unstaffed
            // trade, winter substitution or a physical job has no receipt.
            if (forecast == null) made.putIfAbsent(work.getKey(), 0.0);
            double capacity = job.output() * Profession.levelFactor(person.level(job.skill())) * Mood.outputFactor(person.needs.mood())
                    * RoomVerbs.yieldFactor(s, person.profession) * Settlement.WORK.applyAsDouble(s, person);
            double amount = consume(s, goods, stock, work.getKey(), capacity, job.inputs(), job.surplus(), forecast);
            if (amount <= 0) {
                if (forecast==null && capacity>0 && Double.isFinite(capacity) && work.getValue()>0) {
                    var blocker=blockedInput(s, goods, stock, job);
                    if (blocker!=null) s.recordMiss(person.id, job.id(), blocker);
                }
                continue;
            }
            if (forecast == null) {
                s.recordWork(person.id);
                person.practice(job.skill(), Math.round(amount * 10));
            }
            amount *= work.getValue();
            if (amount <= 0) continue;
            if (forecast != null) forecast.hands.merge(work.getKey(), 1, Integer::sum);
            stock.addStock(work.getKey(), amount);
            if (forecast == null) s.recordOutput(person.id, job.id(), work.getKey(), amount);
            made.merge(work.getKey(), amount, Double::sum);
        }
        RoomVerbs.work(s, goods, jobs, stock, forecast).forEach((good, n) -> made.merge(good, n, Double::sum));
        return made;
    }

    /** Only examine a zero draw, before the next person can consume or replenish its inputs.
     * Prefer an empty store to a protected reserve, then use stable order across recipe reloads.
     */
    private static ShiftIssue blockedInput(Settlement s, CommodityRegistry goods, Market stock, Profession job) {
        ShiftIssue cause=null;
        for (var in:job.inputs().entrySet()) {
            String id=in.getKey();
            if (!(in.getValue()>0) || !(spare(s,goods,stock,id,job.surplus())<=0)) continue;
            var kind=stock.stock(id)>0?ShiftIssue.Kind.PROTECTED:ShiftIssue.Kind.NO_INPUT;
            if (cause==null || kind==ShiftIssue.Kind.NO_INPUT && cause.kind()!=kind
                    || cause.kind()==kind && id.compareTo(cause.subject())<0)
                cause=new ShiftIssue(kind,id);
        }
        return cause;
    }

    /** A recipe can run only as far as its scarcest ingredient, respecting surplus-only inputs. */
    static double consume(Settlement s, CommodityRegistry goods, Market stock, String product, double capacity,
                          Map<String, Double> inputs, boolean surplus, Forecast forecast) {
        if (capacity <= 0) return 0;
        double amount = capacity;
        for (var in : inputs.entrySet()) {
            if (in.getValue() <= 0) continue;
            double spare = spare(s, goods, stock, in.getKey(), surplus);
            amount = Math.min(amount, Math.max(0, spare) / in.getValue());
        }
        for (var in : inputs.entrySet()) {
            if (in.getValue() <= 0) continue;
            String good = in.getKey();
            double taken = amount * in.getValue();
            if (forecast != null) forecast.input(product, good, capacity * in.getValue(),
                    spare(s, goods, stock, good, surplus), taken);
            if (taken > 0) stock.addStock(good, -taken);
        }
        return amount;
    }

    private static double spare(Settlement s, CommodityRegistry goods, Market stock, String id, boolean surplus) {
        return stock.stock(id) - (surplus ? goods.get(id).map(s::target).orElse(0.0) : 0);
    }
}
