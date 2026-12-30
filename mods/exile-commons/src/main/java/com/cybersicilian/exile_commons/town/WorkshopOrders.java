package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.economy.WorkshopCatalog.Batch;
import com.cybersicilian.exile_commons.room.RoomCatalog;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Allocate spare work to the emptiest shelves. Produce through the same MAKE verbs at home and off screen. */
final class WorkshopOrders {
    private record Candidate(Batch batch, int rooms, int hands, double fill, int limit, long rotation) {}

    private WorkshopOrders() {}

    static List<RoomVerbs.Open> plan(Settlement s, CommodityRegistry goods, Market shelves,
                                     WorkshopDay.Forecast forecast) {
        var batches = goods.workshops().batches();
        if (batches.isEmpty() || s.rooms.isEmpty()) return List.of();
        Map<String, Integer> staff = new HashMap<>();
        List<Candidate> ready = new ArrayList<>();
        int position = 0;
        for (var batch : batches) {
            int rooms = Math.min(RoomVerbs.MOST_ROOMS, s.rooms.getOrDefault(batch.room(), 0));
            var c = goods.require(batch.product());
            if (rooms <= 0 || c.minTier().compareTo(s.tier) > 0) continue;
            int workers = staff.computeIfAbsent(batch.trade(), t ->
                    Settlement.REAL_WORK.test(s, t) ? 0 : (int) RoomVerbs.makeWorkers(s, t));
            int hands = Math.min(workers, rooms * Settlement.WORKERS_PER_ROOM);
            if (hands <= 0) continue;
            double stock = shelves.stock(c.id());
            double goal = 2 * Math.max(s.target(c), c.orderSize());
            if (stock >= goal) continue;
            long rotation = position++;
            ready.add(new Candidate(batch, rooms, hands, stock / goal, (int) Math.ceil(goal - stock), rotation));
        }
        if (ready.isEmpty()) return List.of();
        // Settlement.step advances the day before work runs. A preview still sees the previous day.
        long shift = forecast == null ? s.day : s.day + 1;
        long first = Math.floorMod(shift + s.id.getLeastSignificantBits(), ready.size());
        ready.sort(Comparator.comparingDouble(Candidate::fill)
                .thenComparingLong(c -> Math.floorMod(c.rotation() - first, ready.size())));
        var budget = new HashMap<>(staff);
        var seats = new java.util.EnumMap<RoomType, Integer>(RoomType.class);
        var available = new HashMap<String, Double>();
        var planned = new ArrayList<RoomVerbs.Open>();
        for (var request : ready) {
            Batch b = request.batch;
            // A workshop floor has one set of seats even if a smith, joiner and tailor all work there.
            int free = seats.getOrDefault(b.room(), request.rooms * Settlement.WORKERS_PER_ROOM);
            int hands = Math.min(free, Math.min(request.hands, budget.get(b.trade())));
            if (hands <= 0) {
                if (forecast != null) forecast.busy.put(b.product(), b.trade());
                continue;
            }
            boolean equipped = b.improved() != null && s.rooms.getOrDefault(b.improved(), 0) > 0;
            int capacity = b.capacity(equipped);
            var cost = b.cost(equipped);
            int count = Math.min(request.limit, capacity * hands);
            for (var input : cost.entrySet()) {
                double spare = available.computeIfAbsent(input.getKey(), id ->
                        shelves.stock(id) - TownWants.reserve(s, goods.require(id)));
                count = Math.min(count, (int) Math.floor(Math.max(0, spare) / input.getValue() + 1e-8));
            }
            if (count < 1) {
                if (forecast != null) cost.forEach((id, amount) ->
                        forecast.waiting(b.product(), id, amount - available.get(id)));
                continue;
            }
            for (var input : cost.entrySet())
                available.merge(input.getKey(), -count * input.getValue(), Double::sum);
            int used = Math.ceilDiv(count, capacity);
            if (forecast != null) forecast.allocated.put(b.product(), used);
            budget.merge(b.trade(), -used, Integer::sum);
            seats.put(b.room(), free - used);
            // MAKE multiplies by the available workforce. Normalise this allocation to a per-worker rate.
            var u = new RoomCatalog.Unlock(b.trade(), "make", RoomCatalog.Does.MAKE, b.trade(),
                    b.product(), (double) count / request.hands, cost);
            int offset = staff.get(b.trade()) - budget.get(b.trade()) - used;
            planned.add(new RoomVerbs.Open(b.room(), request.rooms, u, offset, used));
        }
        return planned;
    }
}
